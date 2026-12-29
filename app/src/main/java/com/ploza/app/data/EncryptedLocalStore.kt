package com.ploza.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.util.AtomicFile
import com.google.gson.GsonBuilder
import com.ploza.app.domain.Currency
import com.ploza.app.domain.DefaultCatalog
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.NotificationPref
import com.ploza.app.domain.NotificationType
import com.ploza.app.domain.PlozaScheduleEngine
import com.ploza.app.domain.PlozaVaultSnapshot
import com.ploza.app.domain.Recurrence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Abstraction du stockage local permettant l'injection d'un store en mémoire pour les tests JVM.
 */
interface VaultStore {
    val lastRecoveryNotice: String?
        get() = null

    suspend fun load(): PlozaVaultSnapshot
    suspend fun update(transform: (PlozaVaultSnapshot) -> PlozaVaultSnapshot): PlozaVaultSnapshot
    suspend fun replaceAll(snapshot: PlozaVaultSnapshot)
    fun serializePlainJson(snapshot: PlozaVaultSnapshot): String
    fun deserializePlainJson(json: String): PlozaVaultSnapshot
}

/**
 * Store en mémoire thread-safe pour tests unitaires rapides sur JVM.
 */
class InMemoryVaultStore(
    initial: PlozaVaultSnapshot = EncryptedLocalStore.createSeededSnapshot()
) : VaultStore {
    private val mutex = Mutex()
    private val gson = GsonBuilder().disableHtmlEscaping().create()
    private var current: PlozaVaultSnapshot = EncryptedLocalStore.normalizeSnapshot(initial)

    override suspend fun load(): PlozaVaultSnapshot = mutex.withLock { current }

    override suspend fun update(transform: (PlozaVaultSnapshot) -> PlozaVaultSnapshot): PlozaVaultSnapshot =
        mutex.withLock {
            val updated = EncryptedLocalStore.normalizeSnapshot(transform(current))
            current = updated
            updated
        }

    override suspend fun replaceAll(snapshot: PlozaVaultSnapshot) {
        mutex.withLock {
            current = EncryptedLocalStore.normalizeSnapshot(snapshot)
        }
    }

    override fun serializePlainJson(snapshot: PlozaVaultSnapshot): String = gson.toJson(snapshot)

    override fun deserializePlainJson(json: String): PlozaVaultSnapshot {
        val parsed = gson.fromJson(json, PlozaVaultSnapshot::class.java)
            ?: throw IllegalArgumentException("Contenu JSON vide ou invalide.")
        return EncryptedLocalStore.normalizeSnapshot(parsed)
    }
}

/**
 * Stockage local atomique chiffré au repos via AndroidKeyStore (AES-256-GCM) — V3 durcie :
 * - Écriture atomique via AtomicFile + miroir automatique `.bak` de la dernière version saine.
 * - ZÉRO écrasement silencieux en cas d'erreur de déchiffrement : bascule automatique sur `.bak`,
 *   ou mise en quarantaine horodatée du fichier chiffré + notification explicite de récupération.
 * - Migration transparente des schémas v1 / v2 / v3 -> v4.
 */
class EncryptedLocalStore(context: Context) : VaultStore {

    private val appContext = context.applicationContext
    private val storeFile = File(appContext.filesDir, STORE_FILE_NAME)
    private val backupFile = File(appContext.filesDir, BACKUP_STORE_FILE_NAME)
    private val atomicFile = AtomicFile(storeFile)
    private val backupAtomicFile = AtomicFile(backupFile)
    private val mutex = Mutex()
    private val gson = GsonBuilder().disableHtmlEscaping().create()

    @Volatile
    private var cached: PlozaVaultSnapshot? = null

    @Volatile
    override var lastRecoveryNotice: String? = null
        private set

    override suspend fun load(): PlozaVaultSnapshot = mutex.withLock {
        cached?.let { return@withLock it }
        val loaded = withContext(Dispatchers.IO) {
            readFromDiskOrSeed()
        }
        cached = loaded
        loaded
    }

    override suspend fun update(
        transform: (PlozaVaultSnapshot) -> PlozaVaultSnapshot
    ): PlozaVaultSnapshot = mutex.withLock {
        val base = cached ?: withContext(Dispatchers.IO) { readFromDiskOrSeed() }
        val next = normalizeSnapshot(transform(base))
        withContext(Dispatchers.IO) {
            writeEncryptedToDisk(next)
        }
        cached = next
        next
    }

    override suspend fun replaceAll(snapshot: PlozaVaultSnapshot) {
        mutex.withLock {
            val clean = normalizeSnapshot(snapshot)
            withContext(Dispatchers.IO) {
                writeEncryptedToDisk(clean)
            }
            cached = clean
        }
    }

    override fun serializePlainJson(snapshot: PlozaVaultSnapshot): String = gson.toJson(snapshot)

    override fun deserializePlainJson(json: String): PlozaVaultSnapshot {
        val parsed = gson.fromJson(json, PlozaVaultSnapshot::class.java)
            ?: throw IllegalArgumentException("Fichier de sauvegarde invalide.")
        return normalizeSnapshot(parsed)
    }

    private fun readFromDiskOrSeed(): PlozaVaultSnapshot {
        if (!storeFile.exists() && !backupFile.exists()) {
            val seeded = createSeededSnapshot()
            writeEncryptedToDisk(seeded)
            return seeded
        }

        // 1. Lecture primaire
        if (storeFile.exists()) {
            try {
                val rawBytes = atomicFile.readFully()
                val parsed = decryptAndParse(rawBytes)
                mirrorBytesToBackup(rawBytes)
                return parsed
            } catch (_: Exception) {
                // Tentative de repli sur le miroir .bak ci-dessous
            }
        }

        // 2. Repli automatique sur le miroir .bak (reprise après crash matériel ou coupure)
        if (backupFile.exists()) {
            try {
                val bakBytes = backupAtomicFile.readFully()
                val recovered = decryptAndParse(bakBytes)
                writeRawBytesAtomically(atomicFile, bakBytes)
                lastRecoveryNotice = "Données restaurées automatiquement depuis la copie de sécurité locale."
                return recovered
            } catch (_: Exception) {
                // Les deux copies sont illisibles (ex. clé AndroidKeyStore réinitialisée par l'OS)
            }
        }

        // 3. Mise en quarantaine sans jamais détruire le fichier original avant d'initialiser un store propre
        quarantineCorruptedFile(storeFile)
        lastRecoveryNotice =
            "Stockage local mis en quarantaine par sécurité. Vous pouvez importer votre sauvegarde .plz depuis Paramètres."
        val fresh = createSeededSnapshot()
        writeEncryptedToDisk(fresh)
        return fresh
    }

    private fun decryptAndParse(rawBytes: ByteArray): PlozaVaultSnapshot {
        val json = decryptWithKeystore(rawBytes)
        val parsed = gson.fromJson(json, PlozaVaultSnapshot::class.java)
            ?: throw IllegalStateException("Snapshot JSON null.")
        return normalizeSnapshot(parsed)
    }

    private fun quarantineCorruptedFile(source: File) {
        if (!source.exists()) return
        runCatching {
            val quarantine = File(
                appContext.filesDir,
                "ploza_vault_quarantine_${System.currentTimeMillis()}.enc"
            )
            source.copyTo(quarantine, overwrite = true)
        }
    }

    private fun writeEncryptedToDisk(snapshot: PlozaVaultSnapshot) {
        val json = gson.toJson(snapshot)
        val cipherPayload = encryptWithKeystore(json)
        writeRawBytesAtomically(atomicFile, cipherPayload)
        mirrorBytesToBackup(cipherPayload)
    }

    private fun mirrorBytesToBackup(cipherPayload: ByteArray) {
        runCatching {
            writeRawBytesAtomically(backupAtomicFile, cipherPayload)
        }
    }

    private fun writeRawBytesAtomically(target: AtomicFile, bytes: ByteArray) {
        val stream = target.startWrite()
        try {
            stream.write(bytes)
            target.finishWrite(stream)
        } catch (t: Throwable) {
            target.failWrite(stream)
            throw t
        }
    }

    private fun encryptWithKeystore(plainText: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(iv.size.toByte())
            .put(iv)
            .put(encrypted)
            .array()
    }

    private fun decryptWithKeystore(payload: ByteArray): String {
        require(payload.size > 13) { "Fichier chiffré trop court." }
        val buffer = ByteBuffer.wrap(payload)
        val ivLen = buffer.get().toInt() and 0xFF
        require(ivLen in 12..16 && payload.size > 1 + ivLen) { "IV invalide." }
        val iv = ByteArray(ivLen).also { buffer.get(it) }
        val cipherBytes = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(cipherBytes)
        return String(plain, Charsets.UTF_8)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ploza_master_key_v2"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val STORE_FILE_NAME = "ploza_vault_v2.enc"
        private const val BACKUP_STORE_FILE_NAME = "ploza_vault_v2.enc.bak"

        fun createSeededSnapshot(): PlozaVaultSnapshot = PlozaVaultSnapshot(
            schemaVersion = 4,
            entries = emptyList(),
            vaults = emptyList(),
            milestones = emptyList(),
            plannedExpenses = emptyList(),
            categoriesAndSources = DefaultCatalog.allCategoriesAndSources(),
            reconciliations = emptyList(),
            notificationPrefs = DefaultCatalog.notificationPrefs(),
            wallets = DefaultCatalog.defaultWallets(),
            categoryBudgets = emptyList(),
            quickTemplates = emptyList(),
            debts = emptyList()
        )

        /**
         * Migration déterministe v1 / v2 / v3 -> v4 :
         * - Déduplique les identifiants d'écritures en cas d'import ancien.
         * - Normalise les règles de récurrence V3 (ScheduleRule) et peuple anchorDayOfMonth sur les dépenses mensuelles.
         * - Garantit la présence des portefeuilles par défaut et des 9 préférences de notifications.
         */
        @Suppress("USELESS_ELVIS")
        fun normalizeSnapshot(raw: PlozaVaultSnapshot): PlozaVaultSnapshot {
            val seenEntryIds = HashSet<String>()
            val safeEntries = (raw.entries ?: emptyList())
                .filter { e -> e.id.isNotBlank() && seenEntryIds.add(e.id) }
                .map { e -> e.copy(tags = e.tags ?: emptyList()) }
                .sortedWith(compareByDescending<LedgerEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })

            val safeMilestones = (raw.milestones ?: emptyList()).map { ms ->
                ms.copy(occurrenceInDay = ms.occurrenceInDay.coerceAtLeast(1))
            }
            val milestonesCountByVault = safeMilestones.groupingBy { it.vaultId }.eachCount()

            val safeVaults = (raw.vaults ?: emptyList()).map { v ->
                val normRule = v.scheduleRule?.let { r ->
                    PlozaScheduleEngine.normalizeRule(
                        r.copy(
                            daysOfWeek = r.daysOfWeek ?: emptyList(),
                            monthlyWeekOrdinals = r.monthlyWeekOrdinals ?: emptyList()
                        ),
                        v.deadlineEpochDay ?: 0L
                    )
                }
                val totalOcc = v.totalPlannedOccurrences
                    ?: milestonesCountByVault[v.id]?.takeIf { it > 0 }
                v.copy(
                    scheduleRule = normRule,
                    totalPlannedOccurrences = totalOcc
                )
            }

            val safePlanned = (raw.plannedExpenses ?: emptyList())
                .map { p ->
                    val normRule = p.scheduleRule?.let { r ->
                        PlozaScheduleEngine.normalizeRule(
                            r.copy(
                                daysOfWeek = r.daysOfWeek ?: emptyList(),
                                monthlyWeekOrdinals = r.monthlyWeekOrdinals ?: emptyList()
                            ),
                            p.dueEpochDay
                        )
                    }
                    val anchor = p.anchorDayOfMonth ?: if (p.recurrence == Recurrence.MONTHLY) {
                        runCatching { LocalDate.ofEpochDay(p.dueEpochDay).dayOfMonth }.getOrNull()
                    } else null
                    p.copy(
                        scheduleRule = normRule,
                        anchorDayOfMonth = anchor
                    )
                }
                .sortedBy { it.dueEpochDay }

            val existingCatalog = raw.categoriesAndSources ?: emptyList()
            val catalog = if (existingCatalog.isEmpty()) {
                DefaultCatalog.allCategoriesAndSources()
            } else {
                val ids = existingCatalog.map { it.id }.toSet()
                existingCatalog + DefaultCatalog.allCategoriesAndSources().filter { it.id !in ids }
            }

            val existingWallets = raw.wallets ?: emptyList()
            val wallets = if (existingWallets.isEmpty()) {
                DefaultCatalog.defaultWallets()
            } else {
                val hasUsd = existingWallets.any { it.currency == Currency.USD }
                val hasFc = existingWallets.any { it.currency == Currency.FC }
                buildList {
                    addAll(existingWallets)
                    if (!hasFc) addAll(DefaultCatalog.defaultWallets().filter { it.currency == Currency.FC })
                    if (!hasUsd) addAll(DefaultCatalog.defaultWallets().filter { it.currency == Currency.USD })
                }
            }

            val existingPrefsMap = (raw.notificationPrefs ?: emptyList()).associateBy { it.type }
            val fullPrefs = NotificationType.entries.map { type ->
                existingPrefsMap[type] ?: NotificationPref(
                    type = type,
                    enabled = type.defaultEnabled,
                    hour = type.defaultHour,
                    minute = type.defaultMinute
                )
            }

            return raw.copy(
                schemaVersion = 4,
                entries = safeEntries,
                vaults = safeVaults,
                milestones = safeMilestones,
                plannedExpenses = safePlanned,
                categoriesAndSources = catalog,
                reconciliations = (raw.reconciliations ?: emptyList()).sortedByDescending { it.createdAtMillis },
                notificationPrefs = fullPrefs,
                wallets = wallets,
                categoryBudgets = raw.categoryBudgets ?: emptyList(),
                quickTemplates = raw.quickTemplates ?: emptyList(),
                debts = (raw.debts ?: emptyList()).sortedByDescending { it.createdAtMillis }
            )
        }
    }
}

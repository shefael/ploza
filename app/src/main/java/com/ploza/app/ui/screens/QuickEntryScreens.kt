package com.ploza.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ploza.app.data.LocalMediaManager
import com.ploza.app.data.PlozaAppState
import com.ploza.app.data.VoiceMemoPlayer
import com.ploza.app.data.VoiceMemoRecorder
import com.ploza.app.domain.BatchExpenseDraft
import com.ploza.app.domain.BudgetHealth
import com.ploza.app.domain.Currency
import com.ploza.app.domain.ItemKind
import com.ploza.app.domain.LedgerEntry
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaLedgerEngine
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.QuickTemplate
import com.ploza.app.domain.ValidationResult
import com.ploza.app.ui.components.AudioMemoPlayerBar
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.IconPickerGrid
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaNumericKeypad
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.PlozaProgressBar
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.components.StatusChip
import com.ploza.app.ui.components.StatusTone
import com.ploza.app.ui.components.appendNumericKey
import com.ploza.app.ui.components.appendOperatorKey
import com.ploza.app.ui.components.formatAudioSeconds
import com.ploza.app.ui.components.formatEpochDay
import com.ploza.app.ui.components.formatRawNumericInput
import com.ploza.app.ui.theme.PlozaTheme
import kotlinx.coroutines.delay

/**
 * F06 / CA-01 / CA-02 / CA-07 + V2 (P1 / P2 / P3) :
 * Saisie rapide de dépense avec Portefeuilles (Cash / Mobile Money), Raccourcis 1-tap,
 * Calculatrice intégrée, Jauge budget catégorie en direct, Tags, Reçu photo et Mémo vocal local.
 * STRICTEMENT ZÉRO PUBLICITÉ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickExpenseScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    initialCurrency: Currency = Currency.FC,
    initialAmountMinor: Long? = null,
    editingEntry: LedgerEntry? = null,
    onClose: () -> Unit,
    onZeroSpend: () -> Unit,
    onSubmitExpense: (
        amountMinor: Long,
        currency: Currency,
        categoryId: String?,
        categoryName: String,
        originVaultId: String?,
        note: String?,
        dateEpochDay: Long,
        walletId: String?,
        tags: List<String>,
        receiptImagePath: String?,
        voiceMemoPath: String?
    ) -> ValidationResult,
    onModifyExpense: (
        original: LedgerEntry,
        newAmountMinor: Long,
        newCurrency: Currency,
        newCategoryId: String?,
        newCategoryName: String,
        newVaultId: String?,
        newNote: String?,
        newDateEpochDay: Long,
        newWalletId: String?,
        newTags: List<String>,
        newReceiptImagePath: String?,
        newVoiceMemoPath: String?
    ) -> ValidationResult,
    onSubmitBatch: (List<BatchExpenseDraft>) -> ValidationResult,
    onCreateCategory: (String, String) -> ValidationResult,
    onSaveTemplate: (QuickTemplate) -> ValidationResult,
    onDeleteTemplate: (String) -> Unit,
    onNeedArbitrage: (
        currency: Currency,
        amountMinor: Long,
        categoryId: String?,
        categoryName: String,
        note: String?
    ) -> Unit
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current

    var isBatchMode by remember { mutableStateOf(false) }
    var currency by remember { mutableStateOf(editingEntry?.currency ?: initialCurrency) }
    var rawAmount by remember {
        mutableStateOf(
            (editingEntry?.amountMinor ?: initialAmountMinor)?.let { MoneyFormatter.formatBare(it).replace(" ", "") } ?: "0"
        )
    }
    var note by remember { mutableStateOf(editingEntry?.note ?: "") }
    val selectedTags = remember {
        mutableStateListOf<String>().apply { editingEntry?.tags?.let(::addAll) }
    }
    var receiptImagePath by remember { mutableStateOf(editingEntry?.receiptImagePath) }
    var voiceMemoPath by remember { mutableStateOf(editingEntry?.voiceMemoPath) }

    val currencyWallets = remember(state.wallets, currency) {
        state.wallets.filter { it.currency == currency && !it.isArchived }
    }
    var selectedOriginVaultId by remember { mutableStateOf(editingEntry?.vaultId) }
    var selectedWalletId by remember(currencyWallets) {
        mutableStateOf(
            editingEntry?.walletId?.takeIf { id -> currencyWallets.any { it.id == id } }
                ?: currencyWallets.firstOrNull { it.isDefault }?.id
                ?: currencyWallets.firstOrNull()?.id
        )
    }

    var showNoteDialog by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showOriginPicker by remember { mutableStateOf(false) }
    var showCreateCat by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showReceiptDialog by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember {
        mutableStateOf(
            editingEntry != null && (
                !editingEntry.note.isNullOrBlank() ||
                    editingEntry.tags.isNotEmpty() ||
                    editingEntry.receiptImagePath != null ||
                    editingEntry.voiceMemoPath != null
                )
        )
    }
    var selectedDate by remember { mutableStateOf(editingEntry?.dateEpochDay ?: todayEpochDay) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Audio recorder & player (100 % local, avec pré-écoute et nettoyage des brouillons)
    val recorder = remember(context) { VoiceMemoRecorder(context) }
    val player = remember { VoiceMemoPlayer() }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableIntStateOf(0) }
    var isSaved by remember { mutableStateOf(false) }

    LaunchedEffect(isRecordingAudio) {
        if (!isRecordingAudio) {
            recordingElapsedMs = 0
            return@LaunchedEffect
        }
        while (isRecordingAudio && recorder.isRecording) {
            val started = recorder.recordingStartedAtMillis
            if (started > 0L) {
                recordingElapsedMs = (System.currentTimeMillis() - started).toInt().coerceAtLeast(0)
            }
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val danglingAudio = if (recorder.isRecording) recorder.stopRecording() else voiceMemoPath
            player.stop()
            if (!isSaved) {
                LocalMediaManager.deleteDraftMediaFile(danglingAudio, protectedPath = editingEntry?.voiceMemoPath)
                LocalMediaManager.deleteDraftMediaFile(receiptImagePath, protectedPath = editingEntry?.receiptImagePath)
            }
        }
    }

    val startVoiceRecording = {
        player.stop()
        LocalMediaManager.deleteDraftMediaFile(voiceMemoPath, protectedPath = editingEntry?.voiceMemoPath)
        voiceMemoPath = null
        recorder.startRecording(
            onMaxDurationReached = { autoSavedPath ->
                voiceMemoPath = autoSavedPath
                isRecordingAudio = false
            }
        ).onSuccess {
            isRecordingAudio = true
            errorMsg = null
        }.onFailure {
            errorMsg = "Enregistrement vocal indisponible sur cet appareil."
        }
    }

    val requestAudioPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            errorMsg = "Autorisation microphone requise pour le mémo vocal."
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            receiptImagePath = LocalMediaManager.saveReceiptBitmap(context, bmp)
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            receiptImagePath = LocalMediaManager.saveReceiptFromUri(context, uri)
        }
    }

    val categories = state.categoriesAndSources.filter {
        it.kind == ItemKind.EXPENSE_CATEGORY && !it.isHidden
    }
    var selectedCategoryId by remember(categories) {
        mutableStateOf(editingEntry?.categoryOrSourceId ?: categories.firstOrNull()?.id)
    }
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val batchDrafts = remember { mutableStateListOf<BatchExpenseDraft>() }

    val expenseTemplates = remember(state.quickTemplates) {
        state.quickTemplates.filter { !it.isIncome }
    }

    val activeBudgetStatus = remember(currency, selectedCategory, state.fcBudgetStatuses, state.usdBudgetStatuses) {
        val list = if (currency == Currency.USD) state.usdBudgetStatuses else state.fcBudgetStatuses
        selectedCategory?.let { cat ->
            list.firstOrNull {
                it.budget.categoryId == cat.id || it.budget.categoryName.equals(cat.name, ignoreCase = true)
            }
        }
    }

    val hasMathOperator = MoneyFormatter.containsOperator(rawAmount)
    val evaluatedMinor = remember(rawAmount) { MoneyFormatter.parseToMinor(rawAmount) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(PlozaIconCatalog.Close, contentDescription = strings.close, tint = c.textPrimary)
            }
            Text(
                text = if (editingEntry != null) strings.editExpenseTitle else strings.newExpenseTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = c.textPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (editingEntry == null) {
                Box(modifier = Modifier.width(142.dp)) {
                    SegmentedPillRow(
                        items = listOf(false, true),
                        selected = isBatchMode,
                        label = { if (it) strings.batchMode else strings.singleMode },
                        onSelect = { isBatchMode = it }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // V2 (P3) : Barre horizontale des raccourcis 1-tap + Rien dépensé
            if (editingEntry == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(
                        text = strings.nothingSpentToday,
                        tone = StatusTone.NEUTRAL,
                        icon = PlozaIconCatalog.CheckCircle,
                        onClick = {
                            onZeroSpend()
                            onClose()
                        }
                    )
                    expenseTemplates.forEach { tpl ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.chipActiveBg)
                                .border(1.dp, c.accentPrimary, RoundedCornerShape(999.dp))
                                .clickable {
                                    currency = tpl.currency
                                    rawAmount = MoneyFormatter.formatBare(tpl.amountMinor).replace(" ", "")
                                    tpl.categoryOrSourceId?.let { selectedCategoryId = it }
                                    selectedOriginVaultId = null
                                    tpl.walletId?.let { selectedWalletId = it }
                                    note = tpl.label
                                }
                                .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(PlozaIconCatalog.QuickBolt, null, tint = c.accentPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${tpl.label} · ${MoneyFormatter.format(tpl.amountMinor, tpl.currency)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.chipActiveFg
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                PlozaIconCatalog.Close,
                                contentDescription = strings.delete,
                                tint = c.textSecondary,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { onDeleteTemplate(tpl.id) }
                            )
                        }
                    }
                    StatusChip(
                        text = strings.saveAsTemplateLabel,
                        tone = StatusTone.ACCENT,
                        icon = PlozaIconCatalog.QuickBolt,
                        onClick = { showSaveTemplateDialog = true }
                    )
                }
            }

            // Affichage montant + aperçu calculatrice + switch devise
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatRawNumericInput(rawAmount),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = if (hasMathOperator) 26.sp else 36.sp
                        ),
                        color = c.textPrimary
                    )
                    Spacer(Modifier.width(14.dp))
                    CurrencySwitch(
                        selected = currency,
                        onSelect = {
                            currency = it
                            selectedOriginVaultId = null
                            errorMsg = null
                        }
                    )
                }
                if (hasMathOperator && evaluatedMinor != null) {
                    Text(
                        text = "= ${MoneyFormatter.format(evaluatedMinor, currency)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.accentPrimary
                    )
                }
            }

            // Grille 3 colonnes de catégories AVEC icônes Material
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                categories.forEach { cat ->
                    val active = cat.id == selectedCategory?.id
                    val displayLabel = strings.localizedCatalogName(cat)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) c.chipActiveBg else c.cardSurface)
                            .border(
                                1.dp,
                                if (active) c.accentPrimary else c.borderDefault,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedCategoryId = cat.id }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = PlozaIconCatalog.resolve(cat.iconKey),
                            contentDescription = displayLabel,
                            tint = if (active) c.accentPrimary else c.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (active) c.chipActiveFg else c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.subtleSurface)
                        .border(1.dp, c.borderDefault, RoundedCornerShape(12.dp))
                        .clickable { showCreateCat = true }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(PlozaIconCatalog.Add, null, tint = c.accentPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        strings.createNew.removePrefix("+ "),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = c.accentPrimary
                    )
                }
            }

            // V2 (P2) : Jauge d'enveloppe budgétaire en direct pour la catégorie sélectionnée
            activeBudgetStatus?.let { bs ->
                val toneColor = when (bs.health) {
                    BudgetHealth.EXCEEDED -> c.error
                    BudgetHealth.WARNING -> c.warning
                    BudgetHealth.SAFE -> c.success
                }
                PlozaCard(backgroundColor = c.subtleSurface) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Enveloppe ${bs.budget.categoryName} (${strings.budgetCycleLabel(bs.budget.cycle)})",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textPrimary
                        )
                        Text(
                            "${bs.percentUsed} %",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = toneColor
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    PlozaProgressBar(
                        fraction = (bs.percentUsed / 100f).coerceIn(0f, 1f),
                        isOverflow = bs.health == BudgetHealth.EXCEEDED
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (bs.remainingMinor >= 0L) {
                            "Reste ${MoneyFormatter.format(bs.remainingMinor, currency)} · Max conseillé ${MoneyFormatter.format(bs.dailyAllowanceMinor, currency)}/j"
                        } else {
                            "Dépassé de ${MoneyFormatter.format(-bs.remainingMinor, currency)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = toneColor
                    )
                }
            }

            // Méta-options épurées avec Progressive Disclosure (Portefeuille, Date, + Options)
            val originLabel = selectedOriginVaultId?.let { id ->
                val vName = state.vaults.firstOrNull { it.id == id }?.name ?: strings.vaultsTitle
                "Coffre · $vName"
            } ?: currencyWallets.firstOrNull { it.id == selectedWalletId }
                ?.let(strings::localizedWalletName)
                ?: strings.freeBalance

            val activeExtrasCount = listOf(
                note.isNotBlank(),
                selectedTags.isNotEmpty(),
                receiptImagePath != null,
                voiceMemoPath != null || isRecordingAudio
            ).count { it }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetaChip(
                    icon = PlozaIconCatalog.WalletSecondary,
                    text = originLabel,
                    isHighlighted = selectedOriginVaultId != null,
                    onClick = { showOriginPicker = true }
                )
                MetaChip(
                    icon = PlozaIconCatalog.CalendarDay,
                    text = formatEpochDay(selectedDate, todayEpochDay, strings),
                    isHighlighted = selectedDate != todayEpochDay,
                    onClick = { showDatePicker = true }
                )
                MetaChip(
                    icon = PlozaIconCatalog.Add,
                    text = if (activeExtrasCount > 0) "${strings.moreOptionsLabel} ($activeExtrasCount)" else strings.moreOptionsLabel,
                    isHighlighted = showAdvancedOptions || activeExtrasCount > 0,
                    onClick = { showAdvancedOptions = !showAdvancedOptions }
                )
            }

            if (showAdvancedOptions) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetaChip(
                        icon = PlozaIconCatalog.NavEntry,
                        text = if (note.isBlank()) "+ Note" else note.take(14),
                        isHighlighted = note.isNotBlank(),
                        onClick = { showNoteDialog = true }
                    )
                    MetaChip(
                        icon = PlozaIconCatalog.Tag,
                        text = if (selectedTags.isEmpty()) "+ ${strings.tagsLabel}" else selectedTags.joinToString(" ") { "#$it" },
                        isHighlighted = selectedTags.isNotEmpty(),
                        onClick = { showTagsDialog = true }
                    )
                    MetaChip(
                        icon = PlozaIconCatalog.Camera,
                        text = if (receiptImagePath == null) "+ ${strings.receiptPhotoLabel}" else "✓ ${strings.receiptPhotoLabel}",
                        isHighlighted = receiptImagePath != null,
                        onClick = { showReceiptDialog = true }
                    )
                    MetaChip(
                        icon = if (isRecordingAudio) PlozaIconCatalog.Stop else PlozaIconCatalog.Mic,
                        text = when {
                            isRecordingAudio -> "Stop (${formatAudioSeconds(recordingElapsedMs)})"
                            voiceMemoPath != null -> "Réenregistrer"
                            else -> "+ ${strings.voiceMemoLabel}"
                        },
                        isHighlighted = isRecordingAudio || voiceMemoPath != null,
                        onClick = {
                            if (isRecordingAudio) {
                                voiceMemoPath = recorder.stopRecording()
                                isRecordingAudio = false
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    startVoiceRecording()
                                } else {
                                    requestAudioPerm.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    )
                }
            }

            if (isRecordingAudio) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.errorContainer)
                        .clickable {
                            voiceMemoPath = recorder.stopRecording()
                            isRecordingAudio = false
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(PlozaIconCatalog.Mic, null, tint = c.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Enregistrement · ${formatAudioSeconds(recordingElapsedMs)} / 00:30",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.error
                        )
                    }
                    Text(
                        text = "Terminer",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.error
                    )
                }
            } else if (voiceMemoPath != null) {
                AudioMemoPlayerBar(
                    audioPath = voiceMemoPath!!,
                    player = player,
                    strings = strings,
                    onConfirmDelete = {
                        val toDelete = voiceMemoPath
                        voiceMemoPath = null
                        LocalMediaManager.deleteDraftMediaFile(
                            toDelete,
                            protectedPath = editingEntry?.voiceMemoPath
                        )
                    }
                )
            }

            if (isBatchMode && batchDrafts.isNotEmpty()) {
                PlozaCard {
                    Text(
                        "${strings.batchMode} (${batchDrafts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    batchDrafts.forEachIndexed { idx, d ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• ${d.categoryName} — ${MoneyFormatter.format(d.amountMinor, d.currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { batchDrafts.removeAt(idx) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(PlozaIconCatalog.Close, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            InlineValidationBanner(errorMsg)

            PlozaNumericKeypad(
                showComma = true,
                showOperators = showAdvancedOptions || hasMathOperator,
                onDigit = { key ->
                    errorMsg = null
                    rawAmount = appendNumericKey(rawAmount, key)
                },
                onComma = { rawAmount = appendNumericKey(rawAmount, ",") },
                onOperator = { op -> rawAmount = appendOperatorKey(rawAmount, op) },
                onEvaluate = {
                    val res = MoneyFormatter.parseToMinor(rawAmount)
                    if (res != null) {
                        rawAmount = MoneyFormatter.formatBare(res).replace(" ", "")
                    }
                },
                onBackspace = {
                    rawAmount = if (rawAmount.length <= 1) "0" else rawAmount.dropLast(1)
                }
            )

            if (isBatchMode && editingEntry == null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlozaOutlineButton(
                        text = strings.addToBatch,
                        onClick = {
                            val minor = MoneyFormatter.parseToMinor(rawAmount) ?: 0L
                            val cat = selectedCategory
                            if (minor <= 0L || cat == null) {
                                errorMsg = strings.categoryMandatory
                            } else {
                                batchDrafts.add(
                                    BatchExpenseDraft(
                                        amountMinor = minor,
                                        currency = currency,
                                        categoryId = cat.id,
                                        categoryName = strings.localizedCatalogName(cat),
                                        originVaultId = selectedOriginVaultId,
                                        note = note,
                                        dateEpochDay = selectedDate,
                                        walletId = selectedWalletId,
                                        tags = selectedTags.toList()
                                    )
                                )
                                rawAmount = "0"
                                note = ""
                                errorMsg = null
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    PlozaPrimaryButton(
                        text = "${strings.confirm} (${batchDrafts.size})",
                        enabled = batchDrafts.isNotEmpty(),
                        onClick = {
                            val res = onSubmitBatch(batchDrafts.toList())
                            if (res.isValid) {
                                isSaved = true
                                onClose()
                            } else errorMsg = res.errorMessage
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                }
            } else {
                PlozaPrimaryButton(
                    text = if (editingEntry != null) strings.save else strings.validateExpense,
                    onClick = {
                        if (isRecordingAudio) {
                            voiceMemoPath = recorder.stopRecording()
                            isRecordingAudio = false
                        }
                        val minor = MoneyFormatter.parseToMinor(rawAmount) ?: 0L
                        val cat = selectedCategory
                        if (cat == null) {
                            errorMsg = strings.categoryMandatory
                            return@PlozaPrimaryButton
                        }
                        val catLabel = strings.localizedCatalogName(cat)
                        val res = if (editingEntry != null) {
                            onModifyExpense(
                                editingEntry,
                                minor,
                                currency,
                                cat.id,
                                catLabel,
                                selectedOriginVaultId,
                                note,
                                selectedDate,
                                selectedWalletId,
                                selectedTags.toList(),
                                receiptImagePath,
                                voiceMemoPath
                            )
                        } else {
                            onSubmitExpense(
                                minor,
                                currency,
                                cat.id,
                                catLabel,
                                selectedOriginVaultId,
                                note,
                                selectedDate,
                                selectedWalletId,
                                selectedTags.toList(),
                                receiptImagePath,
                                voiceMemoPath
                            )
                        }
                        when {
                            res.isValid -> {
                                isSaved = true
                                onClose()
                            }
                            res.requiresArbitrage -> onNeedArbitrage(currency, minor, cat.id, catLabel, note.takeIf { it.isNotBlank() })
                            else -> errorMsg = res.errorMessage
                        }
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showNoteDialog) {
        var temp by remember { mutableStateOf(note) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(strings.noteOptional) },
            text = { OutlinedTextField(value = temp, onValueChange = { temp = it }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { note = temp; showNoteDialog = false }) { Text(strings.confirm) } },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showTagsDialog) {
        var newTag by remember { mutableStateOf("") }
        val suggestions = listOf("travail", "famille", "urgence", "perso", "transport", "frais")
        AlertDialog(
            onDismissRequest = { showTagsDialog = false },
            title = { Text(strings.tagsLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { tag ->
                            val active = tag in selectedTags
                            StatusChip(
                                text = "#$tag",
                                tone = if (active) StatusTone.ACCENT else StatusTone.NEUTRAL,
                                onClick = {
                                    if (active) selectedTags.remove(tag) else selectedTags.add(tag)
                                }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newTag,
                            onValueChange = { newTag = it },
                            label = { Text("Nouveau tag") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val clean = newTag.trim().removePrefix("#").lowercase()
                            if (clean.isNotBlank() && clean !in selectedTags) {
                                selectedTags.add(clean)
                            }
                            newTag = ""
                        }) { Text("+") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTagsDialog = false }) { Text(strings.confirm) } }
        )
    }

    if (showReceiptDialog) {
        val thumb = remember(receiptImagePath) { LocalMediaManager.loadBitmapThumbnail(receiptImagePath) }
        AlertDialog(
            onDismissRequest = { showReceiptDialog = false },
            title = { Text(strings.receiptPhotoLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = strings.receiptPhotoLabel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    PlozaOutlineButton(
                        text = "Prendre une photo",
                        icon = PlozaIconCatalog.Camera,
                        onClick = {
                            showReceiptDialog = false
                            takePictureLauncher.launch(null)
                        }
                    )
                    PlozaOutlineButton(
                        text = "Choisir depuis la galerie",
                        icon = PlozaIconCatalog.Photo,
                        onClick = {
                            showReceiptDialog = false
                            pickGalleryLauncher.launch("image/*")
                        }
                    )
                    if (receiptImagePath != null) {
                        TextButton(onClick = {
                            val oldReceipt = receiptImagePath
                            receiptImagePath = null
                            LocalMediaManager.deleteDraftMediaFile(oldReceipt, protectedPath = editingEntry?.receiptImagePath)
                            showReceiptDialog = false
                        }) {
                            Text(strings.delete, color = c.error)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showReceiptDialog = false }) { Text(strings.close) } }
        )
    }

    if (showSaveTemplateDialog) {
        var tplLabel by remember { mutableStateOf(note.ifBlank { selectedCategory?.let(strings::localizedCatalogName).orEmpty() }) }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text(strings.quickTemplatesLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tplLabel,
                        onValueChange = { tplLabel = it },
                        label = { Text("Nom du raccourci (ex. Bus matin)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Montant : ${MoneyFormatter.format(evaluatedMinor ?: 0L, currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = evaluatedMinor ?: 0L
                    val cat = selectedCategory
                    if (cat != null && amt > 0L) {
                        val res = onSaveTemplate(
                            QuickTemplate(
                                id = "",
                                label = tplLabel,
                                amountMinor = amt,
                                currency = currency,
                                isIncome = false,
                                categoryOrSourceId = cat.id,
                                categoryOrSourceName = strings.localizedCatalogName(cat),
                                iconKey = cat.iconKey,
                                walletId = selectedWalletId
                            )
                        )
                        if (res.isValid) showSaveTemplateDialog = false else errorMsg = res.errorMessage
                    } else {
                        errorMsg = "Saisissez d'abord un montant > 0 pour créer un raccourci."
                        showSaveTemplateDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showDatePicker) {
        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            title = { Text("${strings.dateLabel} (≤ 7 j)") },
            text = {
                Column {
                    (0L..7L).forEach { delta ->
                        val day = todayEpochDay - delta
                        TextButton(
                            onClick = { selectedDate = day; showDatePicker = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(formatEpochDay(day, todayEpochDay, strings), modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDatePicker = false }) { Text(strings.close) } }
        )
    }

    if (showOriginPicker) {
        val currencyVaults = state.vaults.filter { it.currency == currency && !it.isArchived }
        val summary = if (currency == Currency.USD) state.usdSummary else state.fcSummary
        AlertDialog(
            onDismissRequest = { showOriginPicker = false },
            title = { Text("${strings.originPrefix} (${currency.code})") },
            text = {
                Column {
                    Text(strings.walletsTitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                    summary.walletBalances.forEach { wb ->
                        TextButton(
                            onClick = {
                                selectedOriginVaultId = null
                                selectedWalletId = wb.wallet.id
                                showOriginPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "${strings.localizedWalletName(wb.wallet)} (${MoneyFormatter.format(wb.balanceMinor, currency)})",
                                modifier = Modifier.weight(1f),
                                color = if (selectedOriginVaultId == null && selectedWalletId == wb.wallet.id) c.accentPrimary else c.textPrimary
                            )
                        }
                    }
                    if (currencyVaults.isNotEmpty()) {
                        HorizontalDivider(color = c.borderDefault, modifier = Modifier.padding(vertical = 6.dp))
                        Text(strings.vaultsTitle, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        currencyVaults.forEach { v ->
                            val bal = PlozaLedgerEngine.computeVaultBalance(v.id, state.entries)
                            TextButton(
                                onClick = {
                                    selectedOriginVaultId = v.id
                                    showOriginPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${v.name} (${MoneyFormatter.format(bal, v.currency)})",
                                    modifier = Modifier.weight(1f),
                                    color = if (selectedOriginVaultId == v.id) c.accentPrimary else c.textPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOriginPicker = false }) { Text(strings.close) } }
        )
    }

    if (showCreateCat) {
        var newName by remember { mutableStateOf("") }
        var iconKey by remember { mutableStateOf("shopping_bag") }
        AlertDialog(
            onDismissRequest = { showCreateCat = false },
            title = { Text(strings.createNew) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text(strings.categoryMandatory) }, singleLine = true)
                    IconPickerGrid(selectedKey = iconKey, onSelectKey = { iconKey = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onCreateCategory(newName, iconKey)
                    if (res.isValid) showCreateCat = false else errorMsg = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCreateCat = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun MetaChip(
    icon: ImageVector,
    text: String,
    isHighlighted: Boolean = false,
    onClick: () -> Unit
) {
    val c = PlozaTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isHighlighted) c.chipActiveBg else c.cardSurface)
            .border(1.dp, if (isHighlighted) c.accentPrimary else c.borderDefault, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (isHighlighted) c.accentPrimary else c.textSecondary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = if (isHighlighted) c.chipActiveFg else c.textPrimary
        )
    }
}

/**
 * F05 / RG03 / RG12 + V2 (Portefeuille de réception Espèces / Mobile Money, Tags, Raccourcis) :
 * Saisie et modification (≤ 7 j) d'un revenu. ZÉRO PUBLICITÉ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickIncomeScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    todayEpochDay: Long,
    initialCurrency: Currency = Currency.USD,
    initialAmountMinor: Long? = null,
    editingEntry: LedgerEntry? = null,
    onClose: () -> Unit,
    onSubmitIncome: (
        amountMinor: Long,
        currency: Currency,
        motif: String,
        sourceId: String?,
        sourceName: String,
        destinationVaultId: String?,
        dateEpochDay: Long,
        walletId: String?,
        tags: List<String>,
        voiceMemoPath: String?
    ) -> ValidationResult,
    onModifyIncome: (
        original: LedgerEntry,
        newAmountMinor: Long,
        newCurrency: Currency,
        newSourceId: String?,
        newSourceName: String,
        newMotif: String,
        newVaultId: String?,
        newDateEpochDay: Long,
        newWalletId: String?,
        newTags: List<String>,
        newVoiceMemoPath: String?
    ) -> ValidationResult,
    onCreateSource: (String, String) -> ValidationResult
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current
    var currency by remember { mutableStateOf(editingEntry?.currency ?: initialCurrency) }
    var amountText by remember {
        mutableStateOf(
            (editingEntry?.amountMinor ?: initialAmountMinor)?.let { MoneyFormatter.formatBare(it).replace(" ", "") } ?: ""
        )
    }
    var motif by remember { mutableStateOf(editingEntry?.motif ?: "") }
    var selectedDate by remember { mutableStateOf(editingEntry?.dateEpochDay ?: todayEpochDay) }
    var destinationVaultId by remember { mutableStateOf(editingEntry?.vaultId) }
    var voiceMemoPath by remember { mutableStateOf(editingEntry?.voiceMemoPath) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableIntStateOf(0) }
    var isSaved by remember { mutableStateOf(false) }
    val recorder = remember(context) { VoiceMemoRecorder(context) }
    val player = remember { VoiceMemoPlayer() }

    LaunchedEffect(isRecordingAudio) {
        if (!isRecordingAudio) {
            recordingElapsedMs = 0
            return@LaunchedEffect
        }
        while (isRecordingAudio && recorder.isRecording) {
            val started = recorder.recordingStartedAtMillis
            if (started > 0L) {
                recordingElapsedMs = (System.currentTimeMillis() - started).toInt().coerceAtLeast(0)
            }
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val dangling = if (recorder.isRecording) recorder.stopRecording() else voiceMemoPath
            player.stop()
            if (!isSaved) {
                LocalMediaManager.deleteDraftMediaFile(dangling, protectedPath = editingEntry?.voiceMemoPath)
            }
        }
    }

    val startIncomeRecording = {
        player.stop()
        LocalMediaManager.deleteDraftMediaFile(voiceMemoPath, protectedPath = editingEntry?.voiceMemoPath)
        voiceMemoPath = null
        recorder.startRecording(
            onMaxDurationReached = { saved ->
                voiceMemoPath = saved
                isRecordingAudio = false
            }
        ).onSuccess {
            isRecordingAudio = true
        }
    }

    val requestIncomeAudioPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startIncomeRecording()
    }
    val currencyWallets = remember(state.wallets, currency) {
        state.wallets.filter { it.currency == currency && !it.isArchived }
    }
    var selectedWalletId by remember(currencyWallets) {
        mutableStateOf(
            editingEntry?.walletId?.takeIf { id -> currencyWallets.any { it.id == id } }
                ?: currencyWallets.firstOrNull { it.isDefault }?.id
                ?: currencyWallets.firstOrNull()?.id
        )
    }
    val selectedTags = remember {
        mutableStateListOf<String>().apply { editingEntry?.tags?.let(::addAll) }
    }
    var showCreateSource by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sources = state.categoriesAndSources.filter {
        it.kind == ItemKind.INCOME_SOURCE && !it.isHidden
    }
    var selectedSourceId by remember(sources) {
        mutableStateOf(editingEntry?.categoryOrSourceId ?: sources.firstOrNull()?.id)
    }
    val selectedSource = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()
    val currencyVaults = state.vaults.filter { it.currency == currency && !it.isArchived }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = if (editingEntry != null) strings.editIncomeTitle else strings.newIncomeTitle,
            onBack = onClose
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlozaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text(strings.amount) },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    CurrencySwitch(
                        selected = currency,
                        onSelect = {
                            currency = it
                            destinationVaultId = null
                            errorMsg = null
                        }
                    )
                }
            }

            PlozaCard {
                OutlinedTextField(
                    value = motif,
                    onValueChange = { motif = it; errorMsg = null },
                    label = { Text(strings.motifMandatory) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Text(strings.sourceMandatory, style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sources.forEach { src ->
                        val active = src.id == selectedSource?.id
                        val label = strings.localizedCatalogName(src)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) c.chipActiveBg else c.subtleSurface)
                                .border(1.dp, if (active) c.accentPrimary else c.borderDefault, RoundedCornerShape(999.dp))
                                .clickable { selectedSourceId = src.id }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                PlozaIconCatalog.resolve(src.iconKey),
                                contentDescription = null,
                                tint = if (active) c.accentPrimary else c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) c.chipActiveFg else c.textPrimary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.cardSurface)
                            .border(1.dp, c.borderStrong, RoundedCornerShape(999.dp))
                            .clickable { showCreateSource = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.createNew, style = MaterialTheme.typography.labelLarge, color = c.accentPrimary)
                    }
                }
            }

            // V2 (P1) : Destination explicite par Portefeuille (Espèces, Mobile Money...) ou Coffre
            PlozaCard {
                Text("${strings.destinationLabel} (${strings.walletsTitle} / ${strings.vaultsTitle})", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    currencyWallets.forEach { w ->
                        val active = destinationVaultId == null && selectedWalletId == w.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) c.chipActiveBg else c.subtleSurface)
                                .border(1.dp, if (active) c.accentPrimary else c.borderDefault, RoundedCornerShape(999.dp))
                                .clickable {
                                    destinationVaultId = null
                                    selectedWalletId = w.id
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(PlozaIconCatalog.resolve(w.iconKey), null, tint = if (active) c.accentPrimary else c.textSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.localizedWalletName(w), style = MaterialTheme.typography.labelLarge, color = if (active) c.chipActiveFg else c.textPrimary)
                        }
                    }
                    currencyVaults.forEach { v ->
                        val active = destinationVaultId == v.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) c.chipActiveBg else c.subtleSurface)
                                .border(1.dp, if (active) c.accentPrimary else c.borderDefault, RoundedCornerShape(999.dp))
                                .clickable { destinationVaultId = v.id }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(PlozaIconCatalog.resolve(v.iconKey), null, tint = if (active) c.accentPrimary else c.textSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Coffre · ${v.name}", style = MaterialTheme.typography.labelLarge, color = if (active) c.chipActiveFg else c.textPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${strings.dateLabel} : ${formatEpochDay(selectedDate, todayEpochDay, strings)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary
                    )
                    Row {
                        TextButton(onClick = { if (todayEpochDay - selectedDate < 7) selectedDate -= 1 }) { Text("−1 j") }
                        TextButton(onClick = { if (selectedDate < todayEpochDay) selectedDate += 1 }) { Text("+1 j") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MetaChip(
                    icon = if (isRecordingAudio) PlozaIconCatalog.Stop else PlozaIconCatalog.Mic,
                    text = when {
                        isRecordingAudio -> "Terminer (${formatAudioSeconds(recordingElapsedMs)})"
                        voiceMemoPath != null -> "Réenregistrer le mémo"
                        else -> "+ ${strings.voiceMemoLabel}"
                    },
                    isHighlighted = isRecordingAudio || voiceMemoPath != null,
                    onClick = {
                        if (isRecordingAudio) {
                            voiceMemoPath = recorder.stopRecording()
                            isRecordingAudio = false
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) startIncomeRecording()
                            else requestIncomeAudioPerm.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )
                if (voiceMemoPath != null && !isRecordingAudio) {
                    Spacer(Modifier.height(10.dp))
                    AudioMemoPlayerBar(
                        audioPath = voiceMemoPath!!,
                        player = player,
                        strings = strings,
                        onConfirmDelete = {
                            val old = voiceMemoPath
                            voiceMemoPath = null
                            LocalMediaManager.deleteDraftMediaFile(old, protectedPath = editingEntry?.voiceMemoPath)
                        }
                    )
                }
            }

            InlineValidationBanner(errorMsg)

            PlozaPrimaryButton(
                text = if (editingEntry != null) strings.save else strings.saveIncome,
                onClick = {
                    if (isRecordingAudio) {
                        voiceMemoPath = recorder.stopRecording()
                        isRecordingAudio = false
                    }
                    val minor = MoneyFormatter.parseToMinor(amountText) ?: 0L
                    val srcLabel = selectedSource?.let(strings::localizedCatalogName).orEmpty()
                    val res = if (editingEntry != null) {
                        onModifyIncome(
                            editingEntry,
                            minor,
                            currency,
                            selectedSource?.id,
                            srcLabel,
                            motif,
                            destinationVaultId,
                            selectedDate,
                            selectedWalletId,
                            selectedTags.toList(),
                            voiceMemoPath
                        )
                    } else {
                        onSubmitIncome(
                            minor,
                            currency,
                            motif,
                            selectedSource?.id,
                            srcLabel,
                            destinationVaultId,
                            selectedDate,
                            selectedWalletId,
                            selectedTags.toList(),
                            voiceMemoPath
                        )
                    }
                    if (res.isValid) {
                        isSaved = true
                        onClose()
                    } else errorMsg = res.errorMessage
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCreateSource) {
        var name by remember { mutableStateOf("") }
        var iconKey by remember { mutableStateOf("work") }
        AlertDialog(
            onDismissRequest = { showCreateSource = false },
            title = { Text(strings.createNew) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.sourceMandatory) }, singleLine = true)
                    IconPickerGrid(selectedKey = iconKey, onSelectKey = { iconKey = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onCreateSource(name, iconKey)
                    if (res.isValid) showCreateSource = false else errorMsg = res.errorMessage
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCreateSource = false }) { Text(strings.cancel) } }
        )
    }
}

/**
 * F04.6 / F06 / RG06 / CA-04 : Écran d'arbitrage multi-coffres (retrait global ou dépense > solde libre).
 */
@Composable
fun WithdrawalArbitrageScreen(
    state: PlozaAppState,
    strings: PlozaStrings,
    initialCurrency: Currency,
    initialAmountMinor: Long? = null,
    initialMotif: String = "",
    asExpenseCategoryId: String? = null,
    asExpenseCategoryName: String? = null,
    expenseNote: String? = null,
    plannedExpenseToConfirmId: String? = null,
    onBack: () -> Unit,
    onConfirm: (
        currency: Currency,
        requestedMinor: Long,
        allocations: Map<String, Long>,
        motif: String,
        asExpenseCategoryId: String?,
        asExpenseCategoryName: String?,
        note: String?,
        plannedExpenseToConfirmId: String?
    ) -> ValidationResult
) {
    val c = PlozaTheme.colors
    var currency by remember { mutableStateOf(initialCurrency) }
    var amountText by remember {
        mutableStateOf(initialAmountMinor?.let { MoneyFormatter.formatBare(it).replace(" ", "") } ?: "")
    }
    var motif by remember { mutableStateOf(initialMotif) }
    val allocationsText = remember { mutableStateMapOf<String, String>() }
    val selectedVaults = remember { mutableStateMapOf<String, Boolean>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val summary = if (currency == Currency.USD) state.usdSummary else state.fcSummary
    val activeVaultItems = summary.vaultBalances.filter { !it.vault.isArchived }
    val requestedMinor = MoneyFormatter.parseToMinor(amountText) ?: 0L
    val (fromFree, requiredFromVaults) = PlozaLedgerEngine.computeWithdrawalSplit(
        requestedMinor,
        summary.freeBalanceMinor
    )
    val allocMap = allocationsText.mapValues { (k, v) ->
        if (selectedVaults[k] == true) MoneyFormatter.parseToMinor(v) ?: 0L else 0L
    }
    val allocatedSum = allocMap.values.sum()
    val remaining = requiredFromVaults - allocatedSum

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = "${strings.globalWithdrawalTitle} · ${currency.code}",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (asExpenseCategoryName == null && plannedExpenseToConfirmId == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.vaultCurrencyLabel, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    CurrencySwitch(
                        selected = currency,
                        onSelect = {
                            currency = it
                            allocationsText.clear()
                            selectedVaults.clear()
                        }
                    )
                }
            }

            PlozaCard {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("${strings.amount} (${currency.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.deductedFromFree, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    Text(MoneyFormatter.format(fromFree, currency), style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.complementFromVaults, style = MaterialTheme.typography.bodyMedium, color = c.accentPrimary)
                    Text(
                        MoneyFormatter.format(requiredFromVaults, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.accentPrimary
                    )
                }
            }

            if (requiredFromVaults > 0L) {
                PlozaCard {
                    Text(strings.complementFromVaults, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    activeVaultItems.forEach { vb ->
                        val checked = selectedVaults[vb.vault.id] == true
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedVaults[vb.vault.id] = isChecked
                                        if (isChecked && remaining > 0L) {
                                            val autoFill = minOf(remaining, vb.balanceMinor.coerceAtLeast(0L))
                                            allocationsText[vb.vault.id] = MoneyFormatter.formatBare(autoFill).replace(" ", "")
                                        } else if (!isChecked) {
                                            allocationsText[vb.vault.id] = ""
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = c.accentPrimary)
                                )
                                Icon(
                                    PlozaIconCatalog.resolve(vb.vault.iconKey),
                                    contentDescription = null,
                                    tint = c.accentPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(vb.vault.name, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                                    Text(
                                        MoneyFormatter.format(vb.balanceMinor, currency),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.textSecondary
                                    )
                                }
                                if (checked) {
                                    OutlinedTextField(
                                        value = allocationsText[vb.vault.id] ?: "",
                                        onValueChange = { allocationsText[vb.vault.id] = it },
                                        singleLine = true,
                                        placeholder = { Text("0") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = c.borderDefault, thickness = 1.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    StatusChip(
                        text = if (remaining == 0L) {
                            "${strings.remainingToAllocate} : 0 ${currency.code} · ${strings.allocationComplete}"
                        } else {
                            "${strings.remainingToAllocate} : ${MoneyFormatter.format(remaining, currency)}"
                        },
                        tone = if (remaining == 0L) StatusTone.SUCCESS else StatusTone.WARNING,
                        icon = PlozaIconCatalog.CheckCircle
                    )
                }
            }

            PlozaCard {
                OutlinedTextField(
                    value = motif,
                    onValueChange = { motif = it },
                    label = { Text(strings.motifMandatory) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            InlineValidationBanner(errorMsg)

            PlozaPrimaryButton(
                text = if (requestedMinor > 0L) "${strings.confirm} (${MoneyFormatter.format(requestedMinor, currency)})" else strings.confirm,
                onClick = {
                    val res = onConfirm(
                        currency,
                        requestedMinor,
                        allocMap,
                        motif,
                        asExpenseCategoryId,
                        asExpenseCategoryName,
                        expenseNote,
                        plannedExpenseToConfirmId
                    )
                    if (res.isValid) onBack() else errorMsg = res.errorMessage
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

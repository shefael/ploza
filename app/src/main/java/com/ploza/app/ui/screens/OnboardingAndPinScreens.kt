package com.ploza.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.data.BiometricAuthHelper
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ValidationResult
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaNumericKeypad
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.theme.PlozaTheme

/**
 * F01 — Onboarding non bloquant (4 slides interactifs + choix de langue FR / EN / SW).
 */
@Composable
fun OnboardingWelcomeScreen(
    language: AppLanguage,
    strings: PlozaStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onContinueToPin: () -> Unit
) {
    val c = PlozaTheme.colors
    var currentSlide by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple(PlozaIconCatalog.NavBalances, strings.slide1Title, strings.slide1Desc),
        Triple(PlozaIconCatalog.NavVaults, strings.slide2Title, strings.slide2Desc),
        Triple(PlozaIconCatalog.CheckCircle, strings.slide3Title, strings.slide3Desc),
        Triple(PlozaIconCatalog.Detective, strings.slide4Title, strings.slide4Desc)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onContinueToPin) {
                Text(strings.skipTutorial, color = c.textSecondary, style = MaterialTheme.typography.labelLarge)
            }
            Box(modifier = Modifier.width(164.dp)) {
                SegmentedPillRow(
                    items = AppLanguage.entries,
                    selected = language,
                    label = { it.shortLabel },
                    onSelect = onLanguageChange
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.chipActiveBg)
                    .border(1.5.dp, c.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "P.",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                    color = c.brandWordmark
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "PLŌZA.",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, letterSpacing = 1.sp),
                color = c.brandWordmark
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.onboardingSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            val (icon, title, desc) = slides[currentSlide]
            PlozaCard(onClick = { currentSlide = (currentSlide + 1) % slides.size }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.chipActiveBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = c.accentPrimary, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${currentSlide + 1} / ${slides.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.accentPrimary
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.textSecondary
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                slides.indices.forEach { index ->
                    val active = index == currentSlide
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) c.accentPrimary else c.borderDefault)
                            .clickable { currentSlide = index }
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(PlozaIconCatalog.Shield, null, tint = c.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.localDataNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
            }
            Spacer(Modifier.height(14.dp))
            PlozaPrimaryButton(
                text = if (currentSlide < slides.lastIndex) "${currentSlide + 1}/${slides.size} · ${strings.startSetup}" else strings.startSetup,
                onClick = onContinueToPin
            )
        }
    }
}

/**
 * F01 & F12 — Configuration du PIN obligatoire (min 4 chiffres) + biométrie optionnelle
 * + solde initial USD / FC ignorable + activation optionnelle du rappel 20h.
 */
@Composable
fun OnboardingPinSetupScreen(
    strings: PlozaStrings,
    onBack: () -> Unit,
    onComplete: (
        pin: String,
        biometric: Boolean,
        initialUsdCashMinor: Long?,
        initialFcCashMinor: Long?,
        eveningReminder: Boolean,
        initialUsdMomoMinor: Long?,
        initialFcMomoMinor: Long?
    ) -> ValidationResult
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current
    val biometricSupported = remember(context) { BiometricAuthHelper.isAvailable(context) }

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirmingStep by remember { mutableStateOf(false) }
    var biometric by remember { mutableStateOf(false) }
    // V2 (P1) : Ouvert et mis en avant par défaut pour déclarer d'emblée l'argent disponible
    var showInitialBalance by remember { mutableStateOf(true) }
    var initialFcCash by remember { mutableStateOf("") }
    var initialFcMomo by remember { mutableStateOf("") }
    var initialUsdCash by remember { mutableStateOf("") }
    var initialUsdMomo by remember { mutableStateOf("") }
    var eveningReminder by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val activePinValue = if (isConfirmingStep) confirmPin else pin

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
    ) {
        PlozaTopBar(
            title = strings.securitySetupTitle,
            subtitle = strings.securitySetupSubtitle,
            onBack = {
                if (isConfirmingStep) {
                    isConfirmingStep = false
                    confirmPin = ""
                    errorMsg = null
                } else {
                    onBack()
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlozaCard {
                Text(
                    text = if (isConfirmingStep) strings.confirmPinLabel else strings.pinLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    val dotCount = maxOf(4, activePinValue.length)
                    repeat(dotCount) { index ->
                        val filled = index < activePinValue.length
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (filled) c.accentPrimary else c.subtleSurface)
                                .border(1.5.dp, if (filled) c.accentPrimary else c.borderStrong, CircleShape)
                        )
                    }
                }
                if (biometricSupported) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(PlozaIconCatalog.Fingerprint, null, tint = c.accentPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.enableBiometric, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                        }
                        Switch(
                            checked = biometric,
                            onCheckedChange = { biometric = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                        )
                    }
                }
            }

            if (showInitialBalance) {
                PlozaCard(borderColor = c.accentPrimary) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(strings.declareAvailableMoneyTitle, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            Text(strings.declareAvailableMoneyHint, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                        }
                        TextButton(onClick = {
                            initialFcCash = ""
                            initialFcMomo = ""
                            initialUsdCash = ""
                            initialUsdMomo = ""
                            showInitialBalance = false
                        }) {
                            Text(strings.skipTutorial, color = c.accentPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = initialFcCash,
                            onValueChange = { initialFcCash = it },
                            label = { Text("FC · Espèces") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = initialFcMomo,
                            onValueChange = { initialFcMomo = it },
                            label = { Text("FC · Mobile Money") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = initialUsdCash,
                            onValueChange = { initialUsdCash = it },
                            label = { Text("USD · Espèces") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = initialUsdMomo,
                            onValueChange = { initialUsdMomo = it },
                            label = { Text("USD · Mobile Money") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                PlozaOutlineButton(
                    text = "+ ${strings.declareAvailableMoneyTitle}",
                    icon = PlozaIconCatalog.NavBalances,
                    onClick = { showInitialBalance = true }
                )
            }

            PlozaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(PlozaIconCatalog.Notifications, null, tint = c.accentPrimary)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.eveningReminder20h, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                    }
                    Switch(
                        checked = eveningReminder,
                        onCheckedChange = { eveningReminder = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accentPrimary)
                    )
                }
            }

            InlineValidationBanner(errorMsg)

            PlozaNumericKeypad(
                showComma = false,
                onDigit = { d ->
                    errorMsg = null
                    if (isConfirmingStep) {
                        if (confirmPin.length < 6) confirmPin += d
                    } else {
                        if (pin.length < 6) pin += d
                    }
                },
                onComma = {},
                onBackspace = {
                    errorMsg = null
                    if (isConfirmingStep) {
                        if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    } else {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    }
                }
            )

            PlozaPrimaryButton(
                text = if (!isConfirmingStep) strings.confirmPinLabel else strings.finishOnboardingCta,
                enabled = activePinValue.length >= 4,
                onClick = {
                    if (!isConfirmingStep) {
                        isConfirmingStep = true
                        confirmPin = ""
                    } else {
                        if (confirmPin != pin) {
                            errorMsg = strings.pinMismatchError
                            confirmPin = ""
                        } else {
                            val res = onComplete(
                                pin,
                                biometric && biometricSupported,
                                MoneyFormatter.parseToMinor(initialUsdCash),
                                MoneyFormatter.parseToMinor(initialFcCash),
                                eveningReminder,
                                MoneyFormatter.parseToMinor(initialUsdMomo),
                                MoneyFormatter.parseToMinor(initialFcMomo)
                            )
                            if (!res.isValid) errorMsg = res.errorMessage
                        }
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * F12 — Écran de déverrouillage PIN local + Biométrie native Android.
 */
@Composable
fun PinUnlockScreen(
    strings: PlozaStrings,
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val canUseBiometric = remember(context, biometricEnabled) {
        biometricEnabled && activity != null && BiometricAuthHelper.isAvailable(context)
    }

    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val triggerBiometric = {
        if (activity != null && canUseBiometric) {
            BiometricAuthHelper.prompt(
                activity = activity,
                title = "PLŌZA",
                subtitle = strings.unlockTitle,
                cancelLabel = strings.cancel,
                onSuccess = onBiometricUnlocked,
                onError = { errorMsg = it }
            )
        }
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) triggerBiometric()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(20.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(c.chipActiveBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(PlozaIconCatalog.Lock, null, tint = c.accentPrimary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("PLŌZA.", style = MaterialTheme.typography.headlineLarge, color = c.brandWordmark)
            Spacer(Modifier.height(6.dp))
            Text(strings.unlockTitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                repeat(4.coerceAtLeast(pin.length)) { idx ->
                    val filled = idx < pin.length
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) c.accentPrimary else c.subtleSurface)
                            .border(1.5.dp, if (filled) c.accentPrimary else c.borderStrong, CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            InlineValidationBanner(errorMsg)
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PlozaNumericKeypad(
                showComma = false,
                onDigit = { d ->
                    errorMsg = null
                    if (pin.length < 6) {
                        pin += d
                        if (pin.length >= 4 && onVerifyPin(pin)) {
                            pin = ""
                        }
                    }
                },
                onComma = {},
                onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) }
            )
            PlozaPrimaryButton(
                text = strings.unlockCta,
                enabled = pin.length >= 4,
                onClick = {
                    if (!onVerifyPin(pin)) {
                        errorMsg = strings.wrongPinError
                        pin = ""
                    }
                }
            )
            if (canUseBiometric) {
                PlozaOutlineButton(
                    text = strings.unlockWithBiometric,
                    icon = PlozaIconCatalog.Fingerprint,
                    onClick = triggerBiometric
                )
            }
        }
    }
}

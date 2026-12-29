package com.ploza.app.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ploza.app.data.BiometricAuthHelper
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.Currency
import com.ploza.app.domain.MoneyFormatter
import com.ploza.app.domain.PlozaStrings
import com.ploza.app.domain.ValidationResult
import com.ploza.app.ui.components.CurrencySwitch
import com.ploza.app.ui.components.InlineValidationBanner
import com.ploza.app.ui.components.PlozaCard
import com.ploza.app.ui.components.PlozaIconCatalog
import com.ploza.app.ui.components.PlozaLogoMark
import com.ploza.app.ui.components.PlozaNumericKeypad
import com.ploza.app.ui.components.PlozaOutlineButton
import com.ploza.app.ui.components.PlozaPrimaryButton
import com.ploza.app.ui.components.PlozaTopBar
import com.ploza.app.ui.components.SegmentedPillRow
import com.ploza.app.ui.theme.PlozaTheme

/**
 * Écran 1 — Bienvenue & Choix de langue.
 * Responsabilité unique : présenter l'identité PLŌZA et sélectionner la langue (FR / EN / SW).
 */
@Composable
fun OnboardingWelcomeScreen(
    language: AppLanguage,
    strings: PlozaStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onContinueToPin: () -> Unit
) {
    val c = PlozaTheme.colors
    var currentSlide by rememberSaveable { mutableIntStateOf(0) }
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
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onContinueToPin) {
                Text(
                    text = strings.skipTutorial,
                    color = c.textSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Box(modifier = Modifier.width(156.dp)) {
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
            PlozaLogoMark(
                size = 76.dp,
                cornerRadius = 22.dp,
                glyphPadding = 16.dp
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = "PLŌZA",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 28.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = c.brandWordmark
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.onboardingSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding_slide"
            ) { idx ->
                val (icon, title, desc) = slides[idx]
                PlozaCard(
                    onClick = { currentSlide = (currentSlide + 1) % slides.size }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.subtleSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = c.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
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
            }

            Spacer(Modifier.height(16.dp))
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
                            .height(6.dp)
                            .width(if (active) 22.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) c.textPrimary else c.borderStrong)
                            .clickable { currentSlide = index }
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PlozaIconCatalog.Shield,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.localDataNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
            }
            Spacer(Modifier.height(16.dp))
            PlozaPrimaryButton(
                text = strings.startSetup,
                onClick = onContinueToPin
            )
        }
    }
}

private enum class SetupStep {
    PIN_CREATE,
    PIN_CONFIRM,
    STARTING_BALANCES,
    EVENING_HABIT
}

/**
 * Parcours de configuration initiale strictement séparé (1 écran = 1 responsabilité claire) :
 * 1. Création puis confirmation du code PIN (+ biométrie optionnelle) — aucun champ de montant ni alerte.
 * 2. Déclaration optionnelle des soldes de départ (FC / USD, Espèces / Mobile Money) — sans pavé PIN parasite.
 * 3. Préférence optionnelle du rappel quotidien de 20h00 avant d'entrer dans l'application.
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
    val context = LocalContext.current
    val biometricSupported = remember(context) { BiometricAuthHelper.isAvailable(context) }

    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentStep = SetupStep.entries[stepIndex.coerceIn(0, SetupStep.entries.lastIndex)]

    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var biometric by rememberSaveable { mutableStateOf(false) }

    var initialFcCash by rememberSaveable { mutableStateOf("") }
    var initialFcMomo by rememberSaveable { mutableStateOf("") }
    var initialUsdCash by rememberSaveable { mutableStateOf("") }
    var initialUsdMomo by rememberSaveable { mutableStateOf("") }
    var eveningReminder by rememberSaveable { mutableStateOf(true) }

    var errorMsg by remember { mutableStateOf<String?>(null) }

    val handleStepBack: () -> Unit = {
        errorMsg = null
        when (currentStep) {
            SetupStep.PIN_CREATE -> onBack()
            SetupStep.PIN_CONFIRM -> {
                confirmPin = ""
                stepIndex = SetupStep.PIN_CREATE.ordinal
            }
            SetupStep.STARTING_BALANCES -> {
                confirmPin = ""
                stepIndex = SetupStep.PIN_CREATE.ordinal
            }
            SetupStep.EVENING_HABIT -> {
                stepIndex = SetupStep.STARTING_BALANCES.ordinal
            }
        }
    }

    BackHandler(onBack = handleStepBack)

    AnimatedContent(
        targetState = currentStep,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "setup_step_transition"
    ) { step ->
        when (step) {
            SetupStep.PIN_CREATE,
            SetupStep.PIN_CONFIRM -> {
                val isConfirm = step == SetupStep.PIN_CONFIRM
                val activePin = if (isConfirm) confirmPin else pin

                PinOnlySetupStep(
                    stepIndicator = strings.onboardingStepLabel(1, 3),
                    title = if (isConfirm) strings.pinConfirmTitle else strings.pinCreateTitle,
                    subtitle = if (isConfirm) strings.pinConfirmSubtitle else strings.pinCreateSubtitle,
                    pinValue = activePin,
                    showBiometricOption = !isConfirm && biometricSupported,
                    biometricEnabled = biometric,
                    biometricLabel = strings.enableBiometric,
                    onBiometricChange = { biometric = it },
                    errorMsg = errorMsg,
                    ctaText = strings.continueCta,
                    onBack = handleStepBack,
                    onDigit = { d ->
                        errorMsg = null
                        if (isConfirm) {
                            if (confirmPin.length < 6) confirmPin += d
                        } else {
                            if (pin.length < 6) pin += d
                        }
                    },
                    onBackspace = {
                        errorMsg = null
                        if (isConfirm) {
                            if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                        } else {
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        }
                    },
                    onContinue = {
                        if (!isConfirm) {
                            confirmPin = ""
                            errorMsg = null
                            stepIndex = SetupStep.PIN_CONFIRM.ordinal
                        } else {
                            if (confirmPin != pin) {
                                errorMsg = strings.pinMismatchError
                                confirmPin = ""
                            } else {
                                errorMsg = null
                                stepIndex = SetupStep.STARTING_BALANCES.ordinal
                            }
                        }
                    }
                )
            }

            SetupStep.STARTING_BALANCES -> {
                StartingBalancesSetupStep(
                    strings = strings,
                    stepIndicator = strings.onboardingStepLabel(2, 3),
                    fcCash = initialFcCash,
                    fcMomo = initialFcMomo,
                    usdCash = initialUsdCash,
                    usdMomo = initialUsdMomo,
                    onFcCashChange = { initialFcCash = it },
                    onFcMomoChange = { initialFcMomo = it },
                    onUsdCashChange = { initialUsdCash = it },
                    onUsdMomoChange = { initialUsdMomo = it },
                    onBack = handleStepBack,
                    onSkip = {
                        initialFcCash = ""
                        initialFcMomo = ""
                        initialUsdCash = ""
                        initialUsdMomo = ""
                        errorMsg = null
                        stepIndex = SetupStep.EVENING_HABIT.ordinal
                    },
                    onContinue = {
                        errorMsg = null
                        stepIndex = SetupStep.EVENING_HABIT.ordinal
                    }
                )
            }

            SetupStep.EVENING_HABIT -> {
                EveningHabitSetupStep(
                    strings = strings,
                    stepIndicator = strings.onboardingStepLabel(3, 3),
                    eveningReminder = eveningReminder,
                    onEveningReminderChange = { eveningReminder = it },
                    errorMsg = errorMsg,
                    onBack = handleStepBack,
                    onFinish = {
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
                )
            }
        }
    }
}

@Composable
private fun SetupProgressHeader(
    stepIndicator: String,
    stepNumber: Int,
    totalSteps: Int = 3,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val c = PlozaTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        PlozaTopBar(
            title = "",
            subtitle = null,
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stepIndicator,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    if (trailingAction != null) {
                        Spacer(Modifier.width(8.dp))
                        trailingAction()
                    }
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (i in 1..totalSteps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (i <= stepNumber) c.textPrimary else c.borderDefault)
                )
            }
        }
    }
}

@Composable
private fun PinOnlySetupStep(
    stepIndicator: String,
    title: String,
    subtitle: String,
    pinValue: String,
    showBiometricOption: Boolean,
    biometricEnabled: Boolean,
    biometricLabel: String,
    onBiometricChange: (Boolean) -> Unit,
    errorMsg: String?,
    ctaText: String,
    onBack: () -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onContinue: () -> Unit
) {
    val c = PlozaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        SetupProgressHeader(
            stepIndicator = stepIndicator,
            stepNumber = 1,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PlozaLogoMark(size = 52.dp, cornerRadius = 15.dp, glyphPadding = 11.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            PinDotsRow(length = pinValue.length)

            if (showBiometricOption) {
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.cardSurface)
                        .border(1.dp, c.borderDefault, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = PlozaIconCatalog.Fingerprint,
                            contentDescription = null,
                            tint = c.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = biometricLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary
                        )
                    }
                    Switch(
                        checked = biometricEnabled,
                        onCheckedChange = onBiometricChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.textPrimary)
                    )
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                InlineValidationBanner(errorMsg)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PlozaNumericKeypad(
                showComma = false,
                onDigit = onDigit,
                onComma = {},
                onBackspace = onBackspace
            )
            PlozaPrimaryButton(
                text = ctaText,
                enabled = pinValue.length >= 4,
                onClick = onContinue
            )
        }
    }
}

@Composable
private fun StartingBalancesSetupStep(
    strings: PlozaStrings,
    stepIndicator: String,
    fcCash: String,
    fcMomo: String,
    usdCash: String,
    usdMomo: String,
    onFcCashChange: (String) -> Unit,
    onFcMomoChange: (String) -> Unit,
    onUsdCashChange: (String) -> Unit,
    onUsdMomoChange: (String) -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onContinue: () -> Unit
) {
    val c = PlozaTheme.colors
    var activeCurrency by rememberSaveable { mutableStateOf(Currency.FC) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas)
            .imePadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        SetupProgressHeader(
            stepIndicator = stepIndicator,
            stepNumber = 2,
            onBack = onBack,
            trailingAction = {
                TextButton(onClick = onSkip) {
                    Text(
                        text = strings.skipTutorial,
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                Text(
                    text = strings.startingBalancesScreenTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.startingBalancesScreenSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activeCurrency == Currency.FC) "Franc Congolais (FC)" else "Dollar US (USD)",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
                CurrencySwitch(
                    selected = activeCurrency,
                    onSelect = { activeCurrency = it }
                )
            }

            PlozaCard {
                if (activeCurrency == Currency.FC) {
                    OutlinedTextField(
                        value = fcCash,
                        onValueChange = onFcCashChange,
                        label = { Text("Espèces (FC)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = fcMomo,
                        onValueChange = onFcMomoChange,
                        label = { Text("Mobile Money (FC)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = usdCash,
                        onValueChange = onUsdCashChange,
                        label = { Text("Espèces (USD)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = usdMomo,
                        onValueChange = onUsdMomoChange,
                        label = { Text("Mobile Money (USD)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val otherCurrency = if (activeCurrency == Currency.FC) Currency.USD else Currency.FC
            val otherEntered = if (otherCurrency == Currency.USD) {
                usdCash.isNotBlank() || usdMomo.isNotBlank()
            } else {
                fcCash.isNotBlank() || fcMomo.isNotBlank()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.subtleSurface)
                    .clickable { activeCurrency = otherCurrency }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (otherEntered) {
                        "${otherCurrency.code} renseigné · Modifier"
                    } else {
                        "+ Ajouter aussi un solde en ${otherCurrency.code}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary
                )
                Icon(
                    imageVector = PlozaIconCatalog.ChevronRight,
                    contentDescription = null,
                    tint = c.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val hasAnyValue = listOf(fcCash, fcMomo, usdCash, usdMomo).any { it.isNotBlank() }
            PlozaPrimaryButton(
                text = if (hasAnyValue) strings.continueCta else strings.skipForNow,
                onClick = onContinue
            )
        }
    }
}

@Composable
private fun EveningHabitSetupStep(
    strings: PlozaStrings,
    stepIndicator: String,
    eveningReminder: Boolean,
    onEveningReminderChange: (Boolean) -> Unit,
    errorMsg: String?,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val c = PlozaTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.backgroundCanvas),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        SetupProgressHeader(
            stepIndicator = stepIndicator,
            stepNumber = 3,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.subtleSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PlozaIconCatalog.Notifications,
                    contentDescription = null,
                    tint = c.textPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column {
                Text(
                    text = strings.reminderScreenTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = strings.reminderScreenSubtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.textSecondary
                )
            }

            PlozaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = strings.eveningReminder20h,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Modifiable à tout moment dans les paramètres",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = eveningReminder,
                        onCheckedChange = onEveningReminderChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.textPrimary)
                    )
                }
            }

            InlineValidationBanner(errorMsg)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            PlozaPrimaryButton(
                text = strings.finishOnboardingCta,
                onClick = onFinish
            )
        }
    }
}

@Composable
private fun PinDotsRow(length: Int) {
    val c = PlozaTheme.colors
    val dotCount = maxOf(4, length)
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(dotCount) { index ->
            val filled = index < length
            Box(
                modifier = Modifier
                    .padding(horizontal = 9.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(if (filled) c.textPrimary else ColorTransparent)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) c.textPrimary else c.borderStrong,
                        shape = CircleShape
                    )
            )
        }
    }
}

private val ColorTransparent = androidx.compose.ui.graphics.Color.Transparent

/**
 * F12 — Écran de déverrouillage PIN local + Biométrie native Android.
 * Responsabilité unique : authentification sobre, rapide et lisible.
 */
@Composable
fun PinUnlockScreen(
    strings: PlozaStrings,
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
    onRecoverPinWithCode: (String, String) -> ValidationResult = { _, _ -> ValidationResult.error("Non disponible") },
    onFactoryReset: () -> Unit = {}
) {
    val c = PlozaTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val canUseBiometric = remember(context, biometricEnabled) {
        biometricEnabled && activity != null && BiometricAuthHelper.isAvailable(context)
    }

    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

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
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(12.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlozaLogoMark(size = 64.dp, cornerRadius = 18.dp, glyphPadding = 13.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "PLŌZA",
                style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.sp),
                color = c.brandWordmark
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.unlockTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary
            )
            Spacer(Modifier.height(26.dp))
            PinDotsRow(length = pin.length)
            if (!errorMsg.isNullOrBlank()) {
                Spacer(Modifier.height(16.dp))
                InlineValidationBanner(errorMsg)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                onBackspace = {
                    errorMsg = null
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                }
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
            TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Code PIN oublié ?",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary
                )
            }
        }
    }

    if (showForgotDialog) {
        var recoveryInput by remember { mutableStateOf("") }
        var newPinInput by remember { mutableStateOf("") }
        var recErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Récupération du code PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saisissez votre code de récupération (format PLZ-XXXX-XXXX visible dans Paramètres) pour définir un nouveau PIN sans perdre vos données.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = { recoveryInput = it; recErr = null },
                        label = { Text("Code de récupération") },
                        placeholder = { Text("PLZ-XXXX-XXXX") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { newPinInput = it.filter(Char::isDigit).take(6); recErr = null },
                        label = { Text("Nouveau PIN (4 à 6 chiffres)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    InlineValidationBanner(recErr)
                    TextButton(
                        onClick = {
                            showForgotDialog = false
                            showResetConfirm = true
                        }
                    ) {
                        Text(
                            text = "Code perdu ? Réinitialiser l'application",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val res = onRecoverPinWithCode(recoveryInput, newPinInput)
                    if (res.isValid) {
                        showForgotDialog = false
                    } else {
                        recErr = res.errorMessage
                    }
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Réinitialiser PLŌZA ?") },
            text = {
                Text(
                    text = "Cette action effacera les données locales et le code PIN afin de repartir à zéro. Vous pourrez ensuite réimporter une sauvegarde .plz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onFactoryReset()
                }) {
                    Text(strings.delete, color = c.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

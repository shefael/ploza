package com.ploza.app.domain

/**
 * Localisation complète 100 % hors-ligne FR / EN / SW (F01 / F11 / Section 8).
 * RG13 : Soldes en chiffres et répartition, sans formulation à la 2e personne ("Tu as...").
 */
data class PlozaStrings(
    val language: AppLanguage,
    // Navigation
    val navBalances: String,
    val navEntry: String,
    val navVaults: String,
    val navPlanning: String,
    val navReports: String,
    // Header & common
    val offlineBadge: String,
    val cancel: String,
    val confirm: String,
    val save: String,
    val close: String,
    val edit: String,
    val delete: String,
    val back: String,
    val amount: String,
    val motifMandatory: String,
    val motifOptional: String,
    val noteOptional: String,
    val dateLabel: String,
    val todayWord: String,
    val yesterdayWord: String,
    val tomorrowWord: String,
    // Onboarding & PIN (F01 / F12)
    val skipTutorial: String,
    val startSetup: String,
    val onboardingSubtitle: String,
    val slide1Title: String,
    val slide1Desc: String,
    val slide2Title: String,
    val slide2Desc: String,
    val slide3Title: String,
    val slide3Desc: String,
    val slide4Title: String,
    val slide4Desc: String,
    val localDataNote: String,
    val securitySetupTitle: String,
    val securitySetupSubtitle: String,
    val pinLabel: String,
    val confirmPinLabel: String,
    val pinMismatchError: String,
    val enableBiometric: String,
    val initialBalanceOptional: String,
    val initialUsdLabel: String,
    val initialFcLabel: String,
    val eveningReminder20h: String,
    val finishOnboardingCta: String,
    val unlockTitle: String,
    val unlockWithBiometric: String,
    val unlockCta: String,
    val wrongPinError: String,
    // Home / Balances (F03 / RG01 / RG13)
    val freeBalance: String,
    val reserved: String,
    val indicativeEquivalentPrefix: String,
    val depositFreeBtn: String,
    val withdrawFreeBtn: String,
    val globalWithdrawBtn: String,
    val expenseAction: String,
    val incomeAction: String,
    val vaultsAction: String,
    val detectiveAction: String,
    val todaySectionTitle: String,
    val nothingSpentToday: String,
    val eveningCheckinDone: String,
    val eveningCheckinPending: String,
    val ledgerHistoryTitle: String,
    val ledgerHistorySubtitle: String,
    // Expense & Income Entry (F05 / F06)
    val newExpenseTitle: String,
    val editExpenseTitle: String,
    val newIncomeTitle: String,
    val editIncomeTitle: String,
    val singleMode: String,
    val batchMode: String,
    val addToBatch: String,
    val validateExpense: String,
    val saveIncome: String,
    val createNew: String,
    val originPrefix: String,
    val destinationLabel: String,
    val sourceMandatory: String,
    val categoryMandatory: String,
    // Vaults (F04)
    val vaultsTitle: String,
    val newVaultBtn: String,
    val createVaultTitle: String,
    val editVaultTitle: String,
    val vaultNameMandatory: String,
    val vaultCurrencyLabel: String,
    val vaultWithGoal: String,
    val vaultNoGoalHint: String,
    val targetAmountLabel: String,
    val deadlineDaysLabel: String,
    val depositRhythmLabel: String,
    val requiredRhythmPreview: String,
    val manualCheckboxesNote: String,
    val milestonesTitle: String,
    val checkDepositBtn: String,
    val missedCatchUpBtn: String,
    val checkedBadge: String,
    val depositBtn: String,
    val withdrawBtn: String,
    val transferVaultBtn: String,
    val goalReachedTitle: String,
    val declarePurchaseBtn: String,
    val archiveVaultBtn: String,
    val unarchiveVaultBtn: String,
    val continueSavingBtn: String,
    val showArchivedToggle: String,
    val purchaseRealizedMotif: String,
    // Global Withdrawal & Arbitrage (F04.6)
    val globalWithdrawalTitle: String,
    val deductedFromFree: String,
    val complementFromVaults: String,
    val remainingToAllocate: String,
    val allocationComplete: String,
    // Planning (F07)
    val upcomingTitle: String,
    val planExpenseBtn: String,
    val toPlanUsd: String,
    val toPlanFc: String,
    val zeroImpactNote: String,
    val postponeBtn: String,
    // Detective Reconciliation (F08)
    val detectiveTitle: String,
    val detectiveSubtitle: String,
    val realAmountInHand: String,
    val theoreticalBalanceLabel: String,
    val discrepancyAligned: String,
    val discrepancyDetected: String,
    val discrepancyNeutralHint: String,
    val resolve4PathsTitle: String,
    // Reports (F09)
    val reportsTitle: String,
    val expensesKpi: String,
    val incomeKpi: String,
    val savedKpi: String,
    val savingsRateLabel: String,
    val expensesByCategoryTitle: String,
    val top3CategoriesTitle: String,
    val incomeBySourceTitle: String,
    val savingsByVaultTitle: String,
    val monthlyComparisonTitle: String,
    val adjustmentsInPeriodLabel: String,
    val recommendationTitle: String,
    // Settings (F11 / F12)
    val settingsTitle: String,
    val languageLabel: String,
    val appearanceLabel: String,
    val indicativeRateTitle: String,
    val indicativeRateSubtitle: String,
    val categoriesAndSourcesTitle: String,
    val notificationsSection: String,
    val securityAndDataSection: String,
    val autoLockLabel: String,
    val changePinLabel: String,
    val exportEncryptedFileBtn: String,
    val importEncryptedFileBtn: String,
    val adConsentLabel: String
) {
    fun rhythmLabel(r: DepositRhythm): String = when (language) {
        AppLanguage.FR -> when (r) {
            DepositRhythm.DAILY -> "Jour"
            DepositRhythm.WEEKLY -> "Semaine"
            DepositRhythm.MONTHLY -> "Mois"
        }
        AppLanguage.EN -> when (r) {
            DepositRhythm.DAILY -> "Day"
            DepositRhythm.WEEKLY -> "Week"
            DepositRhythm.MONTHLY -> "Month"
        }
        AppLanguage.SW -> when (r) {
            DepositRhythm.DAILY -> "Siku"
            DepositRhythm.WEEKLY -> "Wiki"
            DepositRhythm.MONTHLY -> "Mwezi"
        }
    }

    fun rhythmUnit(r: DepositRhythm): String = rhythmLabel(r).lowercase()

    fun recurrenceLabel(r: Recurrence): String = when (language) {
        AppLanguage.FR -> when (r) {
            Recurrence.ONCE -> "Unique"
            Recurrence.WEEKLY -> "Hebdomadaire"
            Recurrence.MONTHLY -> "Mensuelle"
        }
        AppLanguage.EN -> when (r) {
            Recurrence.ONCE -> "One-time"
            Recurrence.WEEKLY -> "Weekly"
            Recurrence.MONTHLY -> "Monthly"
        }
        AppLanguage.SW -> when (r) {
            Recurrence.ONCE -> "Mara moja"
            Recurrence.WEEKLY -> "Kila wiki"
            Recurrence.MONTHLY -> "Kila mwezi"
        }
    }

    fun themeLabel(mode: ThemeMode): String = when (language) {
        AppLanguage.FR -> when (mode) {
            ThemeMode.SYSTEM -> "Système"
            ThemeMode.LIGHT -> "Clair"
            ThemeMode.DARK -> "Sombre"
        }
        AppLanguage.EN -> when (mode) {
            ThemeMode.SYSTEM -> "System"
            ThemeMode.LIGHT -> "Light"
            ThemeMode.DARK -> "Dark"
        }
        AppLanguage.SW -> when (mode) {
            ThemeMode.SYSTEM -> "Mfumo"
            ThemeMode.LIGHT -> "Mwanga"
            ThemeMode.DARK -> "Giza"
        }
    }

    fun periodLabel(p: ReportPeriod): String = when (language) {
        AppLanguage.FR -> when (p) {
            ReportPeriod.WEEKLY -> "Hebdo"
            ReportPeriod.MONTHLY -> "Mensuel"
            ReportPeriod.ANNUAL -> "Annuel"
            ReportPeriod.CUSTOM -> "Libre"
            ReportPeriod.CALENDAR -> "Calendrier"
            ReportPeriod.VAULTS -> "Coffres"
        }
        AppLanguage.EN -> when (p) {
            ReportPeriod.WEEKLY -> "Weekly"
            ReportPeriod.MONTHLY -> "Monthly"
            ReportPeriod.ANNUAL -> "Annual"
            ReportPeriod.CUSTOM -> "Custom"
            ReportPeriod.CALENDAR -> "Calendar"
            ReportPeriod.VAULTS -> "Vaults"
        }
        AppLanguage.SW -> when (p) {
            ReportPeriod.WEEKLY -> "Wiki"
            ReportPeriod.MONTHLY -> "Mwezi"
            ReportPeriod.ANNUAL -> "Mwaka"
            ReportPeriod.CUSTOM -> "Maalum"
            ReportPeriod.CALENDAR -> "Kalenda"
            ReportPeriod.VAULTS -> "Hazina"
        }
    }

    // --- V2 Localized Labels (FR / EN / SW) ---
    val walletsTitle: String get() = when (language) {
        AppLanguage.FR -> "Portefeuilles"
        AppLanguage.EN -> "Wallets"
        AppLanguage.SW -> "Pochi"
    }
    val walletTransferTitle: String get() = when (language) {
        AppLanguage.FR -> "Transfert Cash ↔ Mobile Money"
        AppLanguage.EN -> "Wallet transfer (Cash ↔ Mobile)"
        AppLanguage.SW -> "Hamisha Pochi (Taslimu ↔ Simu)"
    }
    val declareAvailableMoneyTitle: String get() = when (language) {
        AppLanguage.FR -> "Argent disponible au départ"
        AppLanguage.EN -> "Starting available money"
        AppLanguage.SW -> "Pesa iliyopo mwanzoni"
    }
    val declareAvailableMoneyHint: String get() = when (language) {
        AppLanguage.FR -> "Déclarer l'argent actuellement en poche / Mobile Money pour déduire ensuite chaque dépense."
        AppLanguage.EN -> "Declare current cash & Mobile Money so daily expenses deduct cleanly from it."
        AppLanguage.SW -> "Tangaza pesa uliyonayo sasa ili matumizi ya kila siku yapunguzwe kwa uwazi."
    }
    val declareNowCta: String get() = when (language) {
        AppLanguage.FR -> "Déclarer l'argent disponible"
        AppLanguage.EN -> "Declare available money"
        AppLanguage.SW -> "Tangaza pesa iliyopo"
    }
    val todayJournalTitle: String get() = when (language) {
        AppLanguage.FR -> "Mouvements d'aujourd'hui"
        AppLanguage.EN -> "Today's movements"
        AppLanguage.SW -> "Miamala ya leo"
    }
    val todayInLabel: String get() = when (language) {
        AppLanguage.FR -> "Entrées"
        AppLanguage.EN -> "Inflows"
        AppLanguage.SW -> "Mapato"
    }
    val todayOutLabel: String get() = when (language) {
        AppLanguage.FR -> "Sorties"
        AppLanguage.EN -> "Outflows"
        AppLanguage.SW -> "Matumizi"
    }
    val budgetsTitle: String get() = when (language) {
        AppLanguage.FR -> "Budgets & Enveloppes"
        AppLanguage.EN -> "Budgets & Envelopes"
        AppLanguage.SW -> "Bajeti na Bahasha"
    }
    val budgetsSubtitle: String get() = when (language) {
        AppLanguage.FR -> "Plafonds déclaratifs par catégorie · Alerte à 80 % et 100 %"
        AppLanguage.EN -> "Category spending limits · 80% and 100% alerts"
        AppLanguage.SW -> "Kikomo cha matumizi kwa kundi · Tahadhari 80% na 100%"
    }
    val debtsTitle: String get() = when (language) {
        AppLanguage.FR -> "Dettes & Prêts"
        AppLanguage.EN -> "Debts & Loans"
        AppLanguage.SW -> "Madeni na Mikopo"
    }
    val owedToMeLabel: String get() = when (language) {
        AppLanguage.FR -> "On me doit"
        AppLanguage.EN -> "Owed to me"
        AppLanguage.SW -> "Ninadai"
    }
    val owedByMeLabel: String get() = when (language) {
        AppLanguage.FR -> "Je dois"
        AppLanguage.EN -> "I owe"
        AppLanguage.SW -> "Ninadaiwa"
    }
    val quickTemplatesLabel: String get() = when (language) {
        AppLanguage.FR -> "Raccourcis 1-tap"
        AppLanguage.EN -> "1-tap shortcuts"
        AppLanguage.SW -> "Njia za mkato"
    }
    val saveAsTemplateLabel: String get() = when (language) {
        AppLanguage.FR -> "+ Raccourci"
        AppLanguage.EN -> "+ Shortcut"
        AppLanguage.SW -> "+ Mkato"
    }
    val receiptPhotoLabel: String get() = when (language) {
        AppLanguage.FR -> "Reçu photo"
        AppLanguage.EN -> "Receipt photo"
        AppLanguage.SW -> "Picha ya risiti"
    }
    val voiceMemoLabel: String get() = when (language) {
        AppLanguage.FR -> "Mémo vocal"
        AppLanguage.EN -> "Voice memo"
        AppLanguage.SW -> "Sauti"
    }
    val tagsLabel: String get() = when (language) {
        AppLanguage.FR -> "Tags"
        AppLanguage.EN -> "Tags"
        AppLanguage.SW -> "Lebo"
    }
    val netCashFlowLabel: String get() = when (language) {
        AppLanguage.FR -> "Flux net"
        AppLanguage.EN -> "Net flow"
        AppLanguage.SW -> "Mtiririko halisi"
    }
    val exportCsvBtn: String get() = when (language) {
        AppLanguage.FR -> "Exporter CSV (Excel / Sheets)"
        AppLanguage.EN -> "Export CSV (Excel / Sheets)"
        AppLanguage.SW -> "Hamisha CSV (Excel / Sheets)"
    }
    val quickActionsMenuTitle: String get() = when (language) {
        AppLanguage.FR -> "Nouvelle opération"
        AppLanguage.EN -> "New entry"
        AppLanguage.SW -> "Kitendo kipya"
    }
    fun onboardingStepLabel(step: Int, total: Int): String = when (language) {
        AppLanguage.FR -> "Étape $step sur $total"
        AppLanguage.EN -> "Step $step of $total"
        AppLanguage.SW -> "Hatua $step kati ya $total"
    }
    val pinCreateTitle: String get() = when (language) {
        AppLanguage.FR -> "Créer votre code PIN"
        AppLanguage.EN -> "Create your PIN code"
        AppLanguage.SW -> "Unda nambari ya PIN"
    }
    val pinCreateSubtitle: String get() = when (language) {
        AppLanguage.FR -> "Protégez l'accès à vos comptes sur cet appareil (4 à 6 chiffres)."
        AppLanguage.EN -> "Protect access to your accounts on this device (4 to 6 digits)."
        AppLanguage.SW -> "Linda ufikiaji wa akaunti zako kwenye kifaa hiki (tarakimu 4–6)."
    }
    val pinConfirmTitle: String get() = when (language) {
        AppLanguage.FR -> "Confirmer votre code PIN"
        AppLanguage.EN -> "Confirm your PIN code"
        AppLanguage.SW -> "Thibitisha PIN yako"
    }
    val pinConfirmSubtitle: String get() = when (language) {
        AppLanguage.FR -> "Saisissez à nouveau le code pour valider."
        AppLanguage.EN -> "Re-enter your PIN code to confirm."
        AppLanguage.SW -> "Ingiza tena nambari yako ya PIN kuthibitisha."
    }
    val continueCta: String get() = when (language) {
        AppLanguage.FR -> "Continuer"
        AppLanguage.EN -> "Continue"
        AppLanguage.SW -> "Endelea"
    }
    val skipForNow: String get() = when (language) {
        AppLanguage.FR -> "Passer pour l'instant"
        AppLanguage.EN -> "Skip for now"
        AppLanguage.SW -> "Ruka kwa sasa"
    }
    val startingBalancesScreenTitle: String get() = when (language) {
        AppLanguage.FR -> "Soldes de départ"
        AppLanguage.EN -> "Starting balances"
        AppLanguage.SW -> "Salio la kuanzia"
    }
    val startingBalancesScreenSubtitle: String get() = when (language) {
        AppLanguage.FR -> "Optionnel · Indiquez l'argent actuellement disponible en espèces ou Mobile Money."
        AppLanguage.EN -> "Optional · Enter the money currently available in cash or Mobile Money."
        AppLanguage.SW -> "Hiari · Weka pesa iliyopo sasa kwa taslimu au Pesa ya Simu."
    }
    val reminderScreenTitle: String get() = when (language) {
        AppLanguage.FR -> "Pointage du soir"
        AppLanguage.EN -> "Evening check-in"
        AppLanguage.SW -> "Ukaguzi wa jioni"
    }
    val reminderScreenSubtitle: String get() = when (language) {
        AppLanguage.FR -> "Un rappel discret chaque soir à 20h00 pour noter votre journée en quelques secondes."
        AppLanguage.EN -> "A discreet daily 8:00 PM reminder to log your day in seconds."
        AppLanguage.SW -> "Kikumbusho tulivu saa 2:00 usiku kurekodi siku yako kwa sekunde chache."
    }
    val moreOptionsLabel: String get() = when (language) {
        AppLanguage.FR -> "Options"
        AppLanguage.EN -> "Options"
        AppLanguage.SW -> "Chaguo"
    }

    fun localizedWalletName(wallet: WalletAccount): String {
        if (wallet.id == "wallet_cash_fc" || wallet.id == "wallet_cash_usd") {
            return when (language) {
                AppLanguage.FR -> "Espèces"
                AppLanguage.EN -> "Cash"
                AppLanguage.SW -> "Taslimu"
            }
        }
        return wallet.name
    }

    fun walletKindLabel(kind: WalletKind): String = when (language) {
        AppLanguage.FR -> when (kind) {
            WalletKind.CASH -> "Espèces"
            WalletKind.MOBILE_MONEY -> "Mobile Money"
            WalletKind.BANK -> "Banque"
            WalletKind.OTHER -> "Autre"
        }
        AppLanguage.EN -> when (kind) {
            WalletKind.CASH -> "Cash"
            WalletKind.MOBILE_MONEY -> "Mobile Money"
            WalletKind.BANK -> "Bank"
            WalletKind.OTHER -> "Other"
        }
        AppLanguage.SW -> when (kind) {
            WalletKind.CASH -> "Taslimu"
            WalletKind.MOBILE_MONEY -> "Pesa ya Simu"
            WalletKind.BANK -> "Benki"
            WalletKind.OTHER -> "Nyingine"
        }
    }

    fun budgetCycleLabel(cycle: BudgetCycle): String = when (language) {
        AppLanguage.FR -> if (cycle == BudgetCycle.WEEKLY) "Hebdomadaire" else "Mensuel"
        AppLanguage.EN -> if (cycle == BudgetCycle.WEEKLY) "Weekly" else "Monthly"
        AppLanguage.SW -> if (cycle == BudgetCycle.WEEKLY) "Kila wiki" else "Kila mwezi"
    }

    fun resolutionTitle(path: ResolutionPath): Pair<String, String> = when (language) {
        AppLanguage.FR -> when (path) {
            ResolutionPath.FORGOTTEN_EXPENSE -> "Dépense oubliée" to "Déclarer une sortie manquante"
            ResolutionPath.FORGOTTEN_INCOME -> "Revenu oublié" to "Déclarer une entrée manquante"
            ResolutionPath.MOTIVATED_ADJUSTMENT -> "Ajustement « perte / inconnue »" to "Motif obligatoire · Visible dans les rapports"
            ResolutionPath.ENTRY_CORRECTION -> "Corriger une saisie erronée" to "Modifier (≤ 7 j) ou annuler par écriture inverse"
        }
        AppLanguage.EN -> when (path) {
            ResolutionPath.FORGOTTEN_EXPENSE -> "Forgotten expense" to "Log a missing expense"
            ResolutionPath.FORGOTTEN_INCOME -> "Forgotten income" to "Log a missing income"
            ResolutionPath.MOTIVATED_ADJUSTMENT -> "'Loss / unknown' adjustment" to "Mandatory reason · Visible in reports"
            ResolutionPath.ENTRY_CORRECTION -> "Fix an erroneous entry" to "Edit (≤ 7d) or reverse via journal entry"
        }
        AppLanguage.SW -> when (path) {
            ResolutionPath.FORGOTTEN_EXPENSE -> "Matumizi yaliyosahaulika" to "Ongeza matumizi yaliyokosekana"
            ResolutionPath.FORGOTTEN_INCOME -> "Mapato yaliyosahaulika" to "Ongeza mapato yaliyokosekana"
            ResolutionPath.MOTIVATED_ADJUSTMENT -> "Marekebisho 'hasara / haijulikani'" to "Sababu lazima · Inaonekana kwenye ripoti"
            ResolutionPath.ENTRY_CORRECTION -> "Sahihisha ingizo lenye kosa" to "Hariri (≤ siku 7) au batilisha kwa ingizo kinyume"
        }
    }

    fun notificationTitleAndHint(type: NotificationType): Pair<String, String> = when (language) {
        AppLanguage.FR -> when (type) {
            NotificationType.EVENING_CHECKIN -> "Pointage du soir" to "Quotidien"
            NotificationType.PLANNING_DUE -> "Rappel planification" to "Jour J"
            NotificationType.VAULT_RHYTHM -> "Rythme de coffre" to "Jour d'échéance à cocher"
            NotificationType.VAULT_MISSED -> "Échéance manquée" to "Le lendemain (+1 j)"
            NotificationType.VAULT_SOON_J7 -> "Échéance coffre proche" to "J-7"
            NotificationType.GOAL_REACHED -> "Objectif atteint (100 %)" to "Immédiat"
            NotificationType.WEEKLY_RECONCILIATION -> "Réconciliation Détective" to "Hebdomadaire (Samedi)"
            NotificationType.RECONCILIATION_MISSED -> "Réconciliation manquée" to "+1 jour (Dimanche)"
            NotificationType.WEEKLY_REPORT -> "Rapport hebdomadaire" to "Dimanche"
        }
        AppLanguage.EN -> when (type) {
            NotificationType.EVENING_CHECKIN -> "Evening check-in" to "Daily"
            NotificationType.PLANNING_DUE -> "Planned expense due" to "Due day"
            NotificationType.VAULT_RHYTHM -> "Vault rhythm due" to "Milestone day"
            NotificationType.VAULT_MISSED -> "Missed milestone" to "Next day (+1d)"
            NotificationType.VAULT_SOON_J7 -> "Vault deadline near" to "D-7"
            NotificationType.GOAL_REACHED -> "Goal reached (100%)" to "Immediate"
            NotificationType.WEEKLY_RECONCILIATION -> "Detective reconciliation" to "Weekly (Saturday)"
            NotificationType.RECONCILIATION_MISSED -> "Missed reconciliation" to "+1 day (Sunday)"
            NotificationType.WEEKLY_REPORT -> "Weekly report" to "Sunday"
        }
        AppLanguage.SW -> when (type) {
            NotificationType.EVENING_CHECKIN -> "Ukaguzi wa jioni" to "Kila siku"
            NotificationType.PLANNING_DUE -> "Kikumbusho cha mpango" to "Siku husika"
            NotificationType.VAULT_RHYTHM -> "Mdundo wa hazina" to "Siku ya kuweka tiki"
            NotificationType.VAULT_MISSED -> "Awamu iliyokosekana" to "Kesho yake (+1)"
            NotificationType.VAULT_SOON_J7 -> "Mwisho wa hazina karibu" to "Siku -7"
            NotificationType.GOAL_REACHED -> "Lengo limefikiwa (100%)" to "Papo hapo"
            NotificationType.WEEKLY_RECONCILIATION -> "Ukaguzi wa Mpelelezi" to "Kila wiki (Jumamosi)"
            NotificationType.RECONCILIATION_MISSED -> "Ukaguzi uliokosekana" to "+Siku 1 (Jumapili)"
            NotificationType.WEEKLY_REPORT -> "Ripoti ya wiki" to "Jumapili"
        }
    }

    fun localizedCatalogName(item: CategoryOrSource): String {
        if (item.isCustom) return item.name
        return when (language) {
            AppLanguage.FR -> item.name
            AppLanguage.EN -> when (item.id) {
                "cat_nourriture" -> "Food"
                "cat_transport" -> "Transport"
                "cat_logement" -> "Housing"
                "cat_communication" -> "Communication"
                "cat_sante" -> "Health"
                "cat_famille" -> "Family"
                "cat_loisirs" -> "Leisure"
                "cat_dette" -> "Debt"
                "cat_autre" -> "Other"
                "src_travail" -> "Salary / Work"
                "src_petit_contrat" -> "Small gig"
                "src_freelance" -> "Freelance"
                "src_parents" -> "Family support"
                "src_vente" -> "Sale"
                "src_cadeau" -> "Gift"
                "src_remboursement" -> "Refund"
                "src_autre" -> "Other"
                else -> item.name
            }
            AppLanguage.SW -> when (item.id) {
                "cat_nourriture" -> "Chakula"
                "cat_transport" -> "Usafiri"
                "cat_logement" -> "Makazi"
                "cat_communication" -> "Mawasiliano"
                "cat_sante" -> "Afya"
                "cat_famille" -> "Familia"
                "cat_loisirs" -> "Burudani"
                "cat_dette" -> "Deni"
                "cat_autre" -> "Nyingine"
                "src_travail" -> "Kazi / Mshahara"
                "src_petit_contrat" -> "Kibarua"
                "src_freelance" -> "Kazi huru"
                "src_parents" -> "Wazazi"
                "src_vente" -> "Mauzo"
                "src_cadeau" -> "Zawadi"
                "src_remboursement" -> "Marejesho"
                "src_autre" -> "Nyingine"
                else -> item.name
            }
        }
    }
}

fun stringsFor(language: AppLanguage): PlozaStrings = when (language) {
    AppLanguage.FR -> PlozaStrings(
        language = AppLanguage.FR,
        navBalances = "Soldes",
        navEntry = "Saisie",
        navVaults = "Coffres",
        navPlanning = "Prévoir",
        navReports = "Rapports",
        offlineBadge = "Hors-ligne",
        cancel = "Annuler",
        confirm = "Confirmer",
        save = "Enregistrer",
        close = "Fermer",
        edit = "Modifier",
        delete = "Supprimer",
        back = "Retour",
        amount = "Montant",
        motifMandatory = "Motif (obligatoire)",
        motifOptional = "Motif (optionnel)",
        noteOptional = "Note (optionnelle)",
        dateLabel = "Date",
        todayWord = "Aujourd'hui",
        yesterdayWord = "Hier",
        tomorrowWord = "Demain",
        skipTutorial = "Passer",
        startSetup = "Commencer",
        onboardingSubtitle = "Your money. Your wisdom.",
        slide1Title = "Solde libre : USD & FC séparés",
        slide1Desc = "L'argent sans but réservé, suivi en USD et en FC séparément, sans jamais les additionner.",
        slide2Title = "Coffres à rythme",
        slide2Desc = "Objectifs d'épargne avec cases à cocher manuelles. L'app n'ajoute jamais rien seule.",
        slide3Title = "Pointage du soir en 3 taps",
        slide3Desc = "Montant → catégorie → valider en moins de 10 secondes, ou « Rien dépensé aujourd'hui ».",
        slide4Title = "Mode Détective & Rapports",
        slide4Desc = "Repérer chaque fuite sans jugement et suivre la discipline d'épargne chaque semaine.",
        localDataNote = "Données chiffrées sur l'appareil · Zéro connexion bancaire",
        securitySetupTitle = "Sécurité & démarrage",
        securitySetupSubtitle = "PIN local obligatoire (4 à 6 chiffres) · Solde initial ignorable",
        pinLabel = "Code PIN (4 à 6 chiffres)",
        confirmPinLabel = "Confirmer le PIN",
        pinMismatchError = "Les deux codes PIN ne correspondent pas.",
        enableBiometric = "Déverrouillage biométrique en complément",
        initialBalanceOptional = "Solde initial par devise (ignorable)",
        initialUsdLabel = "Solde actuel USD",
        initialFcLabel = "Solde actuel FC",
        eveningReminder20h = "Rappel du soir à 20h00",
        finishOnboardingCta = "Démarrer PLŌZA",
        unlockTitle = "Saisir le code PIN",
        unlockWithBiometric = "Biométrie",
        unlockCta = "Déverrouiller",
        wrongPinError = "Code PIN incorrect.",
        freeBalance = "Solde libre",
        reserved = "Réservé",
        indicativeEquivalentPrefix = "Équivalent indicatif",
        depositFreeBtn = "+ Libre",
        withdrawFreeBtn = "− Libre",
        globalWithdrawBtn = "Retrait global",
        expenseAction = "+ Dépense",
        incomeAction = "+ Revenu",
        vaultsAction = "Coffres",
        detectiveAction = "Détective",
        todaySectionTitle = "Aujourd'hui",
        nothingSpentToday = "Rien dépensé aujourd'hui",
        eveningCheckinDone = "Confirmé · Rien dépensé",
        eveningCheckinPending = "Pointage en attente",
        ledgerHistoryTitle = "Journal des écritures",
        ledgerHistorySubtitle = "Filtrable par source, catégorie et période",
        newExpenseTitle = "Nouvelle dépense",
        editExpenseTitle = "Modifier la dépense",
        newIncomeTitle = "Nouveau revenu",
        editIncomeTitle = "Modifier le revenu",
        singleMode = "Simple",
        batchMode = "Groupée",
        addToBatch = "+ Lot",
        validateExpense = "Valider la dépense",
        saveIncome = "Enregistrer le revenu",
        createNew = "+ Créer",
        originPrefix = "Origine",
        destinationLabel = "Destination",
        sourceMandatory = "Source (obligatoire)",
        categoryMandatory = "Catégorie (obligatoire)",
        vaultsTitle = "Coffres",
        newVaultBtn = "Nouveau",
        createVaultTitle = "Nouveau coffre",
        editVaultTitle = "Modifier le coffre",
        vaultNameMandatory = "Nom du coffre (obligatoire)",
        vaultCurrencyLabel = "Devise du coffre",
        vaultWithGoal = "Objectif & échéance",
        vaultNoGoalHint = "Désactiver pour une réserve libre sans cible",
        targetAmountLabel = "Montant cible",
        deadlineDaysLabel = "Échéance (en jours)",
        depositRhythmLabel = "Rythme de dépôt",
        requiredRhythmPreview = "Rythme requis calculé",
        manualCheckboxesNote = "Cases à cocher manuelles · Aucun mouvement automatique",
        milestonesTitle = "Échéances à cocher",
        checkDepositBtn = "Cocher dépôt",
        missedCatchUpBtn = "Manquée · Cocher",
        checkedBadge = "Cochée",
        depositBtn = "Déposer",
        withdrawBtn = "Retirer",
        transferVaultBtn = "Transférer vers un coffre",
        goalReachedTitle = "Objectif atteint (100 %)",
        declarePurchaseBtn = "Déclarer l'achat réalisé",
        archiveVaultBtn = "Archiver le coffre",
        unarchiveVaultBtn = "Désarchiver",
        continueSavingBtn = "Continuer à épargner (> 100 %)",
        showArchivedToggle = "Afficher les coffres archivés",
        purchaseRealizedMotif = "Achat réalisé",
        globalWithdrawalTitle = "Retrait global & Arbitrage",
        deductedFromFree = "Prélevé sur Solde libre",
        complementFromVaults = "Complément à désigner sur coffre(s)",
        remainingToAllocate = "Reste à affecter",
        allocationComplete = "Répartition complète",
        upcomingTitle = "À venir",
        planExpenseBtn = "Planifier",
        toPlanUsd = "À prévoir USD",
        toPlanFc = "À prévoir FC",
        zeroImpactNote = "Rappels uniquement : aucun impact sur les soldes avant confirmation.",
        postponeBtn = "Reporter",
        detectiveTitle = "Réconciliation Détective",
        detectiveSubtitle = "Contrôle séparé USD / FC",
        realAmountInHand = "Montant réel constaté",
        theoreticalBalanceLabel = "Solde théorique",
        discrepancyAligned = "Écart : 0 · Comptes alignés.",
        discrepancyDetected = "Écart constaté",
        discrepancyNeutralHint = "Des dépenses n'ont peut-être pas été déclarées, ou de l'argent est parti sans trace.",
        resolve4PathsTitle = "Résoudre l'écart",
        reportsTitle = "Rapports",
        expensesKpi = "Dépenses",
        incomeKpi = "Revenus",
        savedKpi = "Épargné",
        savingsRateLabel = "Taux d'épargne",
        expensesByCategoryTitle = "Dépenses par catégorie",
        top3CategoriesTitle = "Top 3 catégories de la semaine",
        incomeBySourceTitle = "Revenus par source",
        savingsByVaultTitle = "Épargne par coffre",
        monthlyComparisonTitle = "Comparaison mois par mois",
        adjustmentsInPeriodLabel = "Écarts ajustés (Détective)",
        recommendationTitle = "Conclusion",
        settingsTitle = "Paramètres",
        languageLabel = "Langue",
        appearanceLabel = "Apparence",
        indicativeRateTitle = "Taux indicatif USD ↔ FC",
        indicativeRateSubtitle = "Optionnel · Jamais utilisé pour calculer un solde",
        categoriesAndSourcesTitle = "Catégories & Sources",
        notificationsSection = "NOTIFICATIONS & HORAIRES",
        securityAndDataSection = "SÉCURITÉ & SAUVEGARDE CHIFFRÉE",
        autoLockLabel = "Verrouillage automatique",
        changePinLabel = "Changer le code PIN",
        exportEncryptedFileBtn = "Exporter fichier .plz",
        importEncryptedFileBtn = "Importer fichier .plz",
        adConsentLabel = "Publicité non intrusive"
    )

    AppLanguage.EN -> PlozaStrings(
        language = AppLanguage.EN,
        navBalances = "Balances",
        navEntry = "Entry",
        navVaults = "Vaults",
        navPlanning = "Plan",
        navReports = "Reports",
        offlineBadge = "Offline",
        cancel = "Cancel",
        confirm = "Confirm",
        save = "Save",
        close = "Close",
        edit = "Edit",
        delete = "Delete",
        back = "Back",
        amount = "Amount",
        motifMandatory = "Reason (required)",
        motifOptional = "Reason (optional)",
        noteOptional = "Note (optional)",
        dateLabel = "Date",
        todayWord = "Today",
        yesterdayWord = "Yesterday",
        tomorrowWord = "Tomorrow",
        skipTutorial = "Skip",
        startSetup = "Get started",
        onboardingSubtitle = "Your money. Your wisdom.",
        slide1Title = "Free balance: USD & FC separated",
        slide1Desc = "Unassigned money tracked in USD and FC separately, never added together.",
        slide2Title = "Rhythm savings vaults",
        slide2Desc = "Goal-based vaults with manual check-off boxes. Nothing happens automatically.",
        slide3Title = "Evening check-in in 3 taps",
        slide3Desc = "Amount → category → save in under 10 seconds, or 1-tap 'Nothing spent today'.",
        slide4Title = "Detective mode & Reports",
        slide4Desc = "Spot leaks without judgment and measure savings discipline week after week.",
        localDataNote = "Encrypted on-device storage · Zero bank link",
        securitySetupTitle = "Security & quick start",
        securitySetupSubtitle = "Mandatory local PIN (4–6 digits) · Initial balance skippable",
        pinLabel = "PIN code (4–6 digits)",
        confirmPinLabel = "Confirm PIN",
        pinMismatchError = "PIN codes do not match.",
        enableBiometric = "Enable biometric unlock as well",
        initialBalanceOptional = "Initial balance per currency (optional)",
        initialUsdLabel = "Current USD balance",
        initialFcLabel = "Current FC balance",
        eveningReminder20h = "Daily 8:00 PM check-in reminder",
        finishOnboardingCta = "Start PLŌZA",
        unlockTitle = "Enter local PIN",
        unlockWithBiometric = "Biometrics",
        unlockCta = "Unlock",
        wrongPinError = "Incorrect PIN code.",
        freeBalance = "Free balance",
        reserved = "Reserved",
        indicativeEquivalentPrefix = "Indicative equivalent",
        depositFreeBtn = "+ Free",
        withdrawFreeBtn = "− Free",
        globalWithdrawBtn = "Global withdrawal",
        expenseAction = "+ Expense",
        incomeAction = "+ Income",
        vaultsAction = "Vaults",
        detectiveAction = "Detective",
        todaySectionTitle = "Today",
        nothingSpentToday = "Nothing spent today",
        eveningCheckinDone = "Confirmed · Zero spent",
        eveningCheckinPending = "Check-in pending",
        ledgerHistoryTitle = "Ledger journal",
        ledgerHistorySubtitle = "Filterable by source, category & period",
        newExpenseTitle = "New expense",
        editExpenseTitle = "Edit expense",
        newIncomeTitle = "New income",
        editIncomeTitle = "Edit income",
        singleMode = "Single",
        batchMode = "Batch",
        addToBatch = "+ Batch",
        validateExpense = "Save expense",
        saveIncome = "Save income",
        createNew = "+ Create",
        originPrefix = "Origin",
        destinationLabel = "Destination",
        sourceMandatory = "Source (required)",
        categoryMandatory = "Category (required)",
        vaultsTitle = "Vaults",
        newVaultBtn = "New",
        createVaultTitle = "New vault",
        editVaultTitle = "Edit vault",
        vaultNameMandatory = "Vault name (required)",
        vaultCurrencyLabel = "Vault currency",
        vaultWithGoal = "Target & deadline",
        vaultNoGoalHint = "Turn off for an open reserve without target",
        targetAmountLabel = "Target amount",
        deadlineDaysLabel = "Deadline (in days)",
        depositRhythmLabel = "Deposit rhythm",
        requiredRhythmPreview = "Required rhythm",
        manualCheckboxesNote = "Manual check-off boxes · Zero automatic transfers",
        milestonesTitle = "Milestones to check",
        checkDepositBtn = "Check deposit",
        missedCatchUpBtn = "Missed · Check",
        checkedBadge = "Checked",
        depositBtn = "Deposit",
        withdrawBtn = "Withdraw",
        transferVaultBtn = "Transfer to vault",
        goalReachedTitle = "Goal reached (100%)",
        declarePurchaseBtn = "Declare purchase made",
        archiveVaultBtn = "Archive vault",
        unarchiveVaultBtn = "Unarchive",
        continueSavingBtn = "Keep saving (> 100%)",
        showArchivedToggle = "Show archived vaults",
        purchaseRealizedMotif = "Purchase completed",
        globalWithdrawalTitle = "Global withdrawal & Arbitrage",
        deductedFromFree = "Taken from Free balance",
        complementFromVaults = "Remainder to assign from vault(s)",
        remainingToAllocate = "Remaining to assign",
        allocationComplete = "Allocation complete",
        upcomingTitle = "Upcoming",
        planExpenseBtn = "Schedule",
        toPlanUsd = "Planned USD",
        toPlanFc = "Planned FC",
        zeroImpactNote = "Reminders only: zero impact on balances until confirmed.",
        postponeBtn = "Postpone",
        detectiveTitle = "Detective Reconciliation",
        detectiveSubtitle = "Separate USD / FC check",
        realAmountInHand = "Actual cash / balance counted",
        theoreticalBalanceLabel = "Theoretical balance",
        discrepancyAligned = "Discrepancy: 0 · Balances match.",
        discrepancyDetected = "Discrepancy found",
        discrepancyNeutralHint = "Some expenses may not have been logged, or money left untracked.",
        resolve4PathsTitle = "Resolve discrepancy",
        reportsTitle = "Reports",
        expensesKpi = "Expenses",
        incomeKpi = "Income",
        savedKpi = "Saved",
        savingsRateLabel = "Savings rate",
        expensesByCategoryTitle = "Expenses by category",
        top3CategoriesTitle = "Top 3 categories this week",
        incomeBySourceTitle = "Income by source",
        savingsByVaultTitle = "Savings by vault",
        monthlyComparisonTitle = "Month-by-month comparison",
        adjustmentsInPeriodLabel = "Adjusted discrepancies (Detective)",
        recommendationTitle = "Takeaway",
        settingsTitle = "Settings",
        languageLabel = "Language",
        appearanceLabel = "Appearance",
        indicativeRateTitle = "Indicative USD ↔ FC rate",
        indicativeRateSubtitle = "Optional · Never used to compute any balance",
        categoriesAndSourcesTitle = "Categories & Sources",
        notificationsSection = "NOTIFICATIONS & SCHEDULES",
        securityAndDataSection = "SECURITY & ENCRYPTED BACKUP",
        autoLockLabel = "Auto-lock timeout",
        changePinLabel = "Change PIN code",
        exportEncryptedFileBtn = "Export .plz file",
        importEncryptedFileBtn = "Import .plz file",
        adConsentLabel = "Non-intrusive ads"
    )

    AppLanguage.SW -> PlozaStrings(
        language = AppLanguage.SW,
        navBalances = "Salio",
        navEntry = "Ingiza",
        navVaults = "Hazina",
        navPlanning = "Panga",
        navReports = "Ripoti",
        offlineBadge = "Nje ya mtandao",
        cancel = "Ghairi",
        confirm = "Thibitisha",
        save = "Hifadhi",
        close = "Funga",
        edit = "Hariri",
        delete = "Futa",
        back = "Rudi",
        amount = "Kiasi",
        motifMandatory = "Sababu (lazima)",
        motifOptional = "Sababu (hiari)",
        noteOptional = "Maelezo (hiari)",
        dateLabel = "Tarehe",
        todayWord = "Leo",
        yesterdayWord = "Jana",
        tomorrowWord = "Kesho",
        skipTutorial = "Ruka",
        startSetup = "Anza",
        onboardingSubtitle = "Your money. Your wisdom.",
        slide1Title = "Salio huru: USD na FC tofauti",
        slide1Desc = "Pesa isiyotengwa inafuatiliwa kwa USD na FC tofauti, bila kuchanganywa kamwe.",
        slide2Title = "Hazina zenye mdundo",
        slide2Desc = "Malengo ya akiba yenye visanduku vya kuweka tiki kwa mkono.",
        slide3Title = "Ukaguzi wa jioni kwa miguso 3",
        slide3Desc = "Kiasi → kundi → hifadhi chini ya sekunde 10, au 'Hakuna matumizi leo'.",
        slide4Title = "Mpelelezi na Ripoti",
        slide4Desc = "Gundua upotevu bila lawama na pima nidhamu ya akiba kila wiki.",
        localDataNote = "Data imesimbwa kwenye simu · Hakuna benki",
        securitySetupTitle = "Usalama na kuanza",
        securitySetupSubtitle = "PIN ya simu ni lazima (tarakimu 4–6) · Salio la awali ni hiari",
        pinLabel = "PIN (tarakimu 4–6)",
        confirmPinLabel = "Thibitisha PIN",
        pinMismatchError = "Nambari za PIN hazilingani.",
        enableBiometric = "Washa alama ya kidole pia",
        initialBalanceOptional = "Salio la awali kwa sarafu (hiari)",
        initialUsdLabel = "Salio la sasa USD",
        initialFcLabel = "Salio la sasa FC",
        eveningReminder20h = "Kikumbusho cha jioni saa 2:00 usiku",
        finishOnboardingCta = "Anza PLŌZA",
        unlockTitle = "Ingiza PIN",
        unlockWithBiometric = "Alama ya kidole",
        unlockCta = "Fungua",
        wrongPinError = "PIN si sahihi.",
        freeBalance = "Salio huru",
        reserved = "Imehifadhiwa",
        indicativeEquivalentPrefix = "Thamani ya kukadiria",
        depositFreeBtn = "+ Huru",
        withdrawFreeBtn = "− Huru",
        globalWithdrawBtn = "Toa jumla",
        expenseAction = "+ Matumizi",
        incomeAction = "+ Mapato",
        vaultsAction = "Hazina",
        detectiveAction = "Mpelelezi",
        todaySectionTitle = "Leo",
        nothingSpentToday = "Hakuna matumizi leo",
        eveningCheckinDone = "Imethibitishwa · Hakuna matumizi",
        eveningCheckinPending = "Ukaguzi unasubiri",
        ledgerHistoryTitle = "Daftari la kumbukumbu",
        ledgerHistorySubtitle = "Chuja kwa chanzo, kundi na muda",
        newExpenseTitle = "Matumizi mapya",
        editExpenseTitle = "Hariri matumizi",
        newIncomeTitle = "Mapato mapya",
        editIncomeTitle = "Hariri mapato",
        singleMode = "Moja",
        batchMode = "Kikundi",
        addToBatch = "+ Kikundi",
        validateExpense = "Hifadhi matumizi",
        saveIncome = "Hifadhi mapato",
        createNew = "+ Unda",
        originPrefix = "Chanzo",
        destinationLabel = "Inakokwenda",
        sourceMandatory = "Chanzo (lazima)",
        categoryMandatory = "Kundi (lazima)",
        vaultsTitle = "Hazina",
        newVaultBtn = "Mpya",
        createVaultTitle = "Hazina mpya",
        editVaultTitle = "Hariri hazina",
        vaultNameMandatory = "Jina la hazina (lazima)",
        vaultCurrencyLabel = "Sarafu ya hazina",
        vaultWithGoal = "Lengo na muda",
        vaultNoGoalHint = "Zima kwa akiba bila lengo maalum",
        targetAmountLabel = "Kiasi cha lengo",
        deadlineDaysLabel = "Muda (kwa siku)",
        depositRhythmLabel = "Mdundo wa kuweka",
        requiredRhythmPreview = "Mdundo unaohitajika",
        manualCheckboxesNote = "Visanduku vya kuweka tiki kwa mkono · Hakuna makato ya kiotomatiki",
        milestonesTitle = "Awamu za kuweka tiki",
        checkDepositBtn = "Thibitisha akiba",
        missedCatchUpBtn = "Imekosekana · Weka",
        checkedBadge = "Imewekwa",
        depositBtn = "Weka",
        withdrawBtn = "Toa",
        transferVaultBtn = "Hamisha kwenda hazina",
        goalReachedTitle = "Lengo limefikiwa (100%)",
        declarePurchaseBtn = "Tangaza manunuzi",
        archiveVaultBtn = "Hifadhi hazina kumbukumbu",
        unarchiveVaultBtn = "Rejesha hazina",
        continueSavingBtn = "Endelea kuweka akiba (> 100%)",
        showArchivedToggle = "Onyesha hazina zilizohifadhiwa",
        purchaseRealizedMotif = "Manunuzi yamekamilika",
        globalWithdrawalTitle = "Utoaji mkuu na Mgao",
        deductedFromFree = "Imetolewa kwenye Salio huru",
        complementFromVaults = "Salio kutoka hazina",
        remainingToAllocate = "Bado kugawiwa",
        allocationComplete = "Mgao umekamilika",
        upcomingTitle = "Zijazo",
        planExpenseBtn = "Panga",
        toPlanUsd = "Za kupanga USD",
        toPlanFc = "Za kupanga FC",
        zeroImpactNote = "Vikumbusho pekee: haiathiri salio kabla ya kuthibitishwa.",
        postponeBtn = "Ahirisha",
        detectiveTitle = "Ukaguzi wa Mpelelezi",
        detectiveSubtitle = "Kagua USD / FC tofauti",
        realAmountInHand = "Kiasi halisi mkononi",
        theoreticalBalanceLabel = "Salio la daftari",
        discrepancyAligned = "Tofauti: 0 · Hesabu zinalingana.",
        discrepancyDetected = "Tofauti imepatikana",
        discrepancyNeutralHint = "Huenda matumizi hayakuandikwa, au pesa ilitoka bila kumbukumbu.",
        resolve4PathsTitle = "Tatua tofauti",
        reportsTitle = "Ripoti",
        expensesKpi = "Matumizi",
        incomeKpi = "Mapato",
        savedKpi = "Akiba",
        savingsRateLabel = "Kiwango cha akiba",
        expensesByCategoryTitle = "Matumizi kwa kundi",
        top3CategoriesTitle = "Makundi 3 makuu wiki hii",
        incomeBySourceTitle = "Mapato kwa chanzo",
        savingsByVaultTitle = "Akiba kwa hazina",
        monthlyComparisonTitle = "Ulinganisho wa mwezi kwa mwezi",
        adjustmentsInPeriodLabel = "Marekebisho ya Mpelelezi",
        recommendationTitle = "Hitimisho",
        settingsTitle = "Mipangilio",
        languageLabel = "Lugha",
        appearanceLabel = "Mwonekano",
        indicativeRateTitle = "Kiwango cha USD ↔ FC",
        indicativeRateSubtitle = "Hiari · Haitumiki kuhesabu salio",
        categoriesAndSourcesTitle = "Makundi na Vyanzo",
        notificationsSection = "ARIFA NA MUDA",
        securityAndDataSection = "USALAMA NA HIFADHI ILIYOSIMBWA",
        autoLockLabel = "Kufunga kiotomatiki",
        changePinLabel = "Badilisha PIN",
        exportEncryptedFileBtn = "Hamisha faili .plz",
        importEncryptedFileBtn = "Ingiza faili .plz",
        adConsentLabel = "Matangazo yasiyosumbua"
    )
}

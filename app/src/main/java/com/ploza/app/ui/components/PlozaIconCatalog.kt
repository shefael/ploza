package com.ploza.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Catalogue d'icônes Material Rounded officielles (androidx.compose.material:material-icons-extended).
 * Associe chaque catégorie, source de revenu, coffre, portefeuille et action système à une icône vectorielle nette.
 */
object PlozaIconCatalog {

    // Navigation & Actions principales
    val NavBalances: ImageVector = Icons.Rounded.AccountBalanceWallet
    val NavEntry: ImageVector = Icons.Rounded.EditNote
    val NavVaults: ImageVector = Icons.Rounded.Savings
    val NavPlanning: ImageVector = Icons.Rounded.CalendarMonth
    val NavReports: ImageVector = Icons.Rounded.BarChart

    val WalletSecondary: ImageVector = Icons.Rounded.Wallet
    val Bank: ImageVector = Icons.Rounded.AccountBalance
    val MobilePhone: ImageVector = Icons.Rounded.Smartphone
    val Budget: ImageVector = Icons.Rounded.PieChart
    val Debt: ImageVector = Icons.Rounded.Handshake
    val QuickBolt: ImageVector = Icons.Rounded.Bolt
    val Calculator: ImageVector = Icons.Rounded.Calculate
    val Tag: ImageVector = Icons.Rounded.LocalOffer
    val Camera: ImageVector = Icons.Rounded.CameraAlt
    val Photo: ImageVector = Icons.Rounded.Image
    val Mic: ImageVector = Icons.Rounded.Mic
    val Stop: ImageVector = Icons.Rounded.Stop
    val Play: ImageVector = Icons.Rounded.PlayArrow
    val Pause: ImageVector = Icons.Rounded.Pause
    val CsvTable: ImageVector = Icons.Rounded.TableChart

    val Detective: ImageVector = Icons.AutoMirrored.Rounded.ManageSearch
    val History: ImageVector = Icons.Rounded.History
    val Settings: ImageVector = Icons.Rounded.Settings
    val Filter: ImageVector = Icons.Rounded.FilterList
    val Schedule: ImageVector = Icons.Rounded.Schedule
    val Fingerprint: ImageVector = Icons.Rounded.Fingerprint
    val ExportFile: ImageVector = Icons.Rounded.FileUpload
    val ImportFile: ImageVector = Icons.Rounded.FileDownload
    val Archive: ImageVector = Icons.Rounded.Archive
    val Unarchive: ImageVector = Icons.Rounded.Unarchive
    val SwapVaults: ImageVector = Icons.Rounded.SwapHoriz
    val Arbitrage: ImageVector = Icons.AutoMirrored.Rounded.CompareArrows

    val Add: ImageVector = Icons.Rounded.Add
    val AddCircle: ImageVector = Icons.Rounded.AddCircleOutline
    val RemoveCircle: ImageVector = Icons.Rounded.RemoveCircleOutline
    val Back: ImageVector = Icons.AutoMirrored.Rounded.ArrowBack
    val ChevronRight: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight
    val Close: ImageVector = Icons.Rounded.Close
    val Backspace: ImageVector = Icons.AutoMirrored.Rounded.Backspace
    val Edit: ImageVector = Icons.Rounded.Edit
    val Delete: ImageVector = Icons.Rounded.DeleteOutline
    val Undo: ImageVector = Icons.AutoMirrored.Rounded.Undo
    val CheckCircle: ImageVector = Icons.Rounded.CheckCircle
    val Warning: ImageVector = Icons.Rounded.WarningAmber
    val Error: ImageVector = Icons.Rounded.ErrorOutline
    val Info: ImageVector = Icons.Rounded.Info
    val Lightbulb: ImageVector = Icons.Rounded.Lightbulb
    val Lock: ImageVector = Icons.Rounded.Lock
    val Shield: ImageVector = Icons.Rounded.Shield
    val Notifications: ImageVector = Icons.Rounded.NotificationsActive
    val CalendarDay: ImageVector = Icons.Rounded.CalendarToday
    val CloudOff: ImageVector = Icons.Rounded.CloudOff
    val Airplane: ImageVector = Icons.Rounded.AirplanemodeActive
    val EmptyBox: ImageVector = Icons.Rounded.Inventory2
    val Visible: ImageVector = Icons.Rounded.Visibility
    val Hidden: ImageVector = Icons.Rounded.VisibilityOff

    val selectableVaultAndCategoryIcons: List<Pair<String, ImageVector>> = listOf(
        "savings" to Icons.Rounded.Savings,
        "wallet" to Icons.Rounded.Wallet,
        "smartphone" to Icons.Rounded.Smartphone,
        "account_balance" to Icons.Rounded.AccountBalance,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "phone_android" to Icons.Rounded.PhoneAndroid,
        "home" to Icons.Rounded.Home,
        "school" to Icons.Rounded.School,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "restaurant" to Icons.Rounded.Restaurant,
        "directions_bus" to Icons.Rounded.DirectionsBus,
        "medical_services" to Icons.Rounded.MedicalServices,
        "flight" to Icons.Rounded.Flight,
        "work" to Icons.Rounded.Work,
        "laptop" to Icons.Rounded.LaptopMac,
        "storefront" to Icons.Rounded.Storefront,
        "groups" to Icons.Rounded.Groups,
        "handshake" to Icons.Rounded.Handshake,
        "build" to Icons.Rounded.Build,
        "bolt" to Icons.Rounded.Bolt,
        "shield" to Icons.Rounded.Shield,
        "star" to Icons.Rounded.Star
    )

    fun resolve(iconKey: String?): ImageVector = when (iconKey) {
        "wallet" -> Icons.Rounded.Wallet
        "account_balance", "bank" -> Icons.Rounded.AccountBalance
        "handshake", "debt" -> Icons.Rounded.Handshake
        "pie_chart", "budget" -> Icons.Rounded.PieChart
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_bus" -> Icons.Rounded.DirectionsBus
        "home" -> Icons.Rounded.Home
        "smartphone", "phone_android" -> Icons.Rounded.Smartphone
        "medical_services" -> Icons.Rounded.MedicalServices
        "groups", "group" -> Icons.Rounded.Groups
        "sports_esports" -> Icons.Rounded.SportsEsports
        "receipt_long" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "work" -> Icons.Rounded.Work
        "assignment" -> Icons.AutoMirrored.Rounded.Assignment
        "laptop" -> Icons.Rounded.LaptopMac
        "family_restroom" -> Icons.Rounded.FamilyRestroom
        "storefront" -> Icons.Rounded.Storefront
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "replay" -> Icons.Rounded.Replay
        "more_horiz" -> Icons.Rounded.MoreHoriz
        "savings" -> Icons.Rounded.Savings
        "directions_car" -> Icons.Rounded.DirectionsCar
        "school" -> Icons.Rounded.School
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "flight" -> Icons.Rounded.Flight
        "build" -> Icons.Rounded.Build
        "bolt" -> Icons.Rounded.Bolt
        "shield" -> Icons.Rounded.Shield
        "star" -> Icons.Rounded.Star
        else -> Icons.Rounded.Category
    }
}

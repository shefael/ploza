package com.ploza.app.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ploza.app.data.PlozaAppState
import com.ploza.app.data.PlozaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel MVVM survivant aux rotations d'écran et centralisant l'état UI + état hors-ligne (CA-08).
 */
class PlozaViewModel(
    application: Application,
    val repository: PlozaRepository
) : AndroidViewModel(application) {

    val uiState: StateFlow<PlozaAppState> = repository.state

    private val _isAirplaneMode = MutableStateFlow(readAirplaneMode(application))
    val isAirplaneMode: StateFlow<Boolean> = _isAirplaneMode.asStateFlow()

    private val _showInterstitialAd = MutableStateFlow(false)
    val showInterstitialAd: StateFlow<Boolean> = _showInterstitialAd.asStateFlow()

    private var reportViewsCount = 0

    fun refreshConnectivityState() {
        _isAirplaneMode.value = readAirplaneMode(getApplication())
    }

    /**
     * Section 8 : Interstitiel discret hors de tout flux de saisie/réconciliation
     * (uniquement lors de la consultation répétée des rapports, si en ligne et consentement accordé).
     */
    fun onReportsTabVisited() {
        refreshConnectivityState()
        val state = uiState.value
        if (_isAirplaneMode.value || !state.adConsentGranted) return
        reportViewsCount++
        if (reportViewsCount % 3 == 0) {
            _showInterstitialAd.value = true
        }
    }

    fun dismissInterstitialAd() {
        _showInterstitialAd.value = false
    }

    companion object {
        private fun readAirplaneMode(app: Application): Boolean = try {
            Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        } catch (_: Exception) {
            true
        }

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PlozaViewModel(
                        application = application,
                        repository = PlozaRepository.getInstance(application)
                    ) as T
                }
            }
    }
}

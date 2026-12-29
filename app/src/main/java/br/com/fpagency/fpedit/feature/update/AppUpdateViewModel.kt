package br.com.fpagency.fpedit.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val appUpdateChecker: AppUpdateChecker,
) : ViewModel() {

    private val _updateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val updateInfo: StateFlow<AppUpdateInfo?> = _updateInfo.asStateFlow()

    @Volatile
    private var isChecking = false

    init {
        checkForUpdates()
    }

    fun checkForUpdates() {
        if (isChecking) return
        isChecking = true
        viewModelScope.launch {
            try {
                val latest = appUpdateChecker.checkForMandatoryUpdate()
                if (latest != null) {
                    _updateInfo.value = latest
                }
            } finally {
                isChecking = false
            }
        }
    }
}

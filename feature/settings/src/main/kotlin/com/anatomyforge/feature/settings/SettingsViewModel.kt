package com.anatomyforge.feature.settings

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    suspend fun exportText(): String = repository.exportBackup()

    /** 读不出来或格式不对时给 -1，界面用一句人话说清楚。 */
    suspend fun importText(text: String): Int = try {
        repository.importBackup(text)
    } catch (e: Exception) {
        -1
    }
}

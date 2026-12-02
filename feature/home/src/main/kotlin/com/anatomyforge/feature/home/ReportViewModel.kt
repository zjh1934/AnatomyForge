package com.anatomyforge.feature.home

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.StudyReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    val report: Flow<StudyReport> = repository.report()

    /** 日序号直接就是北京时间的 epochDay，三十天格子底下标日期用得上。 */
    fun label(day: Long): String {
        val date = LocalDate.ofEpochDay(day)
        return "${date.monthValue}/${date.dayOfMonth}"
    }
}

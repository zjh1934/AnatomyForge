package com.anatomyforge.feature.atlas

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.Structure
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 十四经分组与穴名检索都从同一份只读词表算，页面只管输入与展示。 */
@HiltViewModel
class MeridianViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    private val points: List<Structure> = repository.listBySystem(MERIDIAN)

    val total: Int get() = points.size

    fun groups(query: String): List<Pair<String, List<Structure>>> {
        val q = query.trim()
        return repository.meridians().mapNotNull { meridian ->
            val rows = points.filter { point ->
                point.region == meridian && (q.isEmpty() || matches(point, q))
            }
            if (rows.isEmpty()) null else meridian to rows
        }
    }

    private fun matches(point: Structure, q: String): Boolean =
        point.zhCn.contains(q, true) || point.en.contains(q, true) ||
            point.fma.contains(q, true) || point.region.contains(q, true) ||
            point.function.contains(q, true)

    private companion object {
        const val MERIDIAN = "经络穴位"
    }
}

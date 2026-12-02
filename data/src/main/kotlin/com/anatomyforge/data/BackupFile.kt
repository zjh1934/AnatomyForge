package com.anatomyforge.data

import kotlinx.serialization.Serializable

/** 备份文件自带软件名与格式版本，导入时先认名字再合并，换机恢复一眼能对上。 */
@Serializable
data class BackupFile(
    val app: String = "层见",
    val format: Int = 1,
    val exportedAt: Long = 0L,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val wrongs: List<WrongEntity> = emptyList(),
    val events: List<StudyEventEntity> = emptyList(),
)

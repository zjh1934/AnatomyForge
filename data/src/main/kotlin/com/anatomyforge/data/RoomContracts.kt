package com.anatomyforge.data

/** 结构词表是 APK 内只读资产，Room 存用户自己的收藏、笔记、错题与学习流水。 */
object RoomContracts {
    const val DB_NAME = "anatomy_user.db"
    const val DB_VERSION = 2
    val TABLES = listOf("bookmark", "wrong_question", "study_event")
}

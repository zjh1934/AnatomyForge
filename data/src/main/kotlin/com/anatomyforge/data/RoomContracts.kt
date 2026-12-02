package com.anatomyforge.data

/** Room 实体与预置 anatomy.db；表级 FRAS 见 aoci.database.txt
 *  表结构变更必须同步 aoci.database.txt 与 aoci.code.txt */
object RoomContracts {
    const val DB_NAME = "anatomy.db"
    const val DB_VERSION = 1
    val TABLES = listOf(
        "structure", "structure_alias", "mesh_asset", "asset_pack",
        "question", "exam_paper", "wrong_book", "bookmark",
        "annotation", "history", "motion", "acupoint", "imaging_slice",
    )
}

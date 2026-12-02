package com.anatomyforge.data

/** 首启 22MB 可玩；全量约 590MB；低内存机强制 LOD2；Doze 下需前台服务 */
interface AssetPackManager {
    fun download(packId: String)
    fun pause(packId: String)
    fun resume(packId: String)
    fun verify(packId: String): Boolean
    fun clear(packId: String)
}

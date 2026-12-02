package com.anatomyforge.data

import com.anatomyforge.domain.AssetRepository

/** 抽象资产来源；运行时零网络，构建期工具不得成为运行时依赖 */
interface AssetProvider : AssetRepository {
    fun get(fma: String): String?
    fun listPacks(): List<String>
}

package com.anatomyforge.feature.rehab

/**
 * 康复与运动 · 模块对外契约（骨架占位，非最终实现）
 *
 * 职责：肌筋膜链、触发点、牵伸、脊柱侧弯、运动医学与训练建议
 * 计划缝合上游：预渲染图集 + 内容包；运动处方更名「训练建议」以避医疗类目误判
 *
 * 硬约束：
 *  - 仅依赖 :domain，不得出现 filament / WebView / Room 导入
 *  - 渲染能力一律经 SceneContract / UseCase，模块不知道谁在画
 *  - 导航一律发 NavCommand，不引其他模块 UI
 *  - 原 3DBody 会员墙功能在本模块全部默认开放，禁止任何权限判断
 *  - 上游接入前须完成 CONTRIBUTING.md 的缝合五步与 ATTRIBUTION 登记
 */
interface RehabContract {
    /** 模块入口能力集合，具体实现由 :app 经 Hilt 装配 */
    val featureId: String
        get() = "rehab"

    /** 由 NavCommand 驱动的能力调用入口；返回是否消费 */
    fun onCommand(command: String, payload: String = ""): Boolean
}

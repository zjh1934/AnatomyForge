package com.anatomyforge.feature.imaging

/**
 * 影像对照 · 模块对外契约（骨架占位，非最终实现）
 *
 * 职责：CT/X 光/麻醉超声、影像病例、断层与 3D 共屏、切片同步
 * 计划缝合上游：OHIF/Viewers MPL-2.0（只配置不改源码）；dwv GPL-3.0 禁内联
 *
 * 硬约束：
 *  - 仅依赖 :domain，不得出现 filament / WebView / Room 导入
 *  - 渲染能力一律经 SceneContract / UseCase，模块不知道谁在画
 *  - 导航一律发 NavCommand，不引其他模块 UI
 *  - 原 3DBody 会员墙功能在本模块全部默认开放，禁止任何权限判断
 *  - 上游接入前须完成 CONTRIBUTING.md 的缝合五步与 ATTRIBUTION 登记
 */
interface ImagingContract {
    /** 模块入口能力集合，具体实现由 :app 经 Hilt 装配 */
    val featureId: String
        get() = "imaging"

    /** 由 NavCommand 驱动的能力调用入口；返回是否消费 */
    fun onCommand(command: String, payload: String = ""): Boolean
}

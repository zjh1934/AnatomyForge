package com.anatomyforge.feature.section

/**
 * 剖面与断层 · 模块对外契约（骨架占位，非最终实现）
 *
 * 职责：水平/矢状/冠状三轴剖切、模板缓冲封盖、断层图集叠加、实物断层
 * 计划缝合上游：three/examples clipping_stencil 算法移植 + Filament 自定义材质
 *
 * 硬约束：
 *  - 仅依赖 :domain，不得出现 filament / WebView / Room 导入
 *  - 渲染能力一律经 SceneContract / UseCase，模块不知道谁在画
 *  - 导航一律发 NavCommand，不引其他模块 UI
 *  - 原 3DBody 会员墙功能在本模块全部默认开放，禁止任何权限判断
 *  - 上游接入前须完成 CONTRIBUTING.md 的缝合五步与 ATTRIBUTION 登记
 */
interface SectionContract {
    /** 模块入口能力集合，具体实现由 :app 经 Hilt 装配 */
    val featureId: String
        get() = "section"

    /** 由 NavCommand 驱动的能力调用入口；返回是否消费 */
    fun onCommand(command: String, payload: String = ""): Boolean
}

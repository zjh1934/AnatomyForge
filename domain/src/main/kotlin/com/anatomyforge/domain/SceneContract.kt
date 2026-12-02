package com.anatomyforge.domain

import kotlinx.coroutines.flow.Flow

/** 可见性模式：显示 / 隐藏 / X 光 / 独显 */
enum class VisMode { SHOW, HIDE, XRAY, ISOLATE }
enum class Plane { SAGITTAL, CORONAL, AXIAL }
data class SnapSpec(val width: Int, val height: Int, val withAnnotation: Boolean = false)

/**
 * 唯一渲染契约。Filament 与 WebView 两套后端同签名实现。
 * 铁律：渲染后端不持有业务状态；状态唯一源在 ViewModel；同一时刻单后端可见。
 * 剖切位置、AI Function Calling、DICOM 切片同步共用本接口。
 */
interface SceneBackend {
    fun load(manifestRef: String)
    fun select(fma: String, focus: Boolean = true)
    fun setVisibility(fma: String, mode: VisMode)
    fun setClip(plane: Plane, mm: Float, cap: Boolean = true)
    fun playMotion(id: String, t: Float)
    fun snapshot(spec: SnapSpec): String
    val events: Flow<SceneEvent>
}

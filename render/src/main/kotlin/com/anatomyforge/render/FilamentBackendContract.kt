package com.anatomyforge.render

/** Filament 后端边界：裁剪平面 / 图层 / X 光材质 / 截图 / Draco 注册
 *  onPause 停 Choreographer，onResume 起；EGL 丢失须重建场景；排除 sceneform 遗留符号 */
interface FilamentBackendContract {
    fun registerDracoDecoder()
    fun applyClip(plane: String, mm: Float)
    fun readPixels(width: Int, height: Int): String
}

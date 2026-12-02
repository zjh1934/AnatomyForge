package com.anatomyforge.domain

import kotlinx.serialization.Serializable

/** 跨引擎消息一律走本密封类序列化 JSON；WebView 侧 window.__bridge.post */
@Serializable
sealed interface SceneEvent {
    @Serializable data class Tap(val fma: String, val worldX: Float, val worldY: Float, val worldZ: Float) : SceneEvent
    @Serializable data class Slice(val mm: Float, val plane: String) : SceneEvent
    @Serializable data object Ready : SceneEvent
    @Serializable data class Fps(val value: Int) : SceneEvent
}

package com.anatomyforge.domain

import kotlinx.serialization.Serializable

/** 题库「在 3D 中查看」与 AI「定位甲状腺」走同一条路；模块间不互引 UI */
@Serializable
sealed interface NavCommand {
    @Serializable data class To(val fma: String) : NavCommand
    @Serializable data class Quiz(val chapter: String) : NavCommand
    @Serializable data class Section(val plane: String, val mm: Float) : NavCommand
}

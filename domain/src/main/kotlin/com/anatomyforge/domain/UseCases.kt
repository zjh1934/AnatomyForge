package com.anatomyforge.domain

/** 能力用例：feature 层永远不知道谁在画 */
interface ClipUseCase { operator fun invoke(plane: Plane, mm: Float) }
interface FocusUseCase { operator fun invoke(fma: String) }
interface SnapshotUseCase { operator fun invoke(spec: SnapSpec): String }

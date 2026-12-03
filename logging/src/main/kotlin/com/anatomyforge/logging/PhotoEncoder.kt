package com.anatomyforge.logging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * 机主从相册选中的图，在手机端重编码成纯像素 JPEG。
 * Bitmap 解码与 compress 不带 EXIF，GPS、设备型号、拍摄参数随这一步全部丢掉；
 * 旋转角度按官方 ExifInterface 读出来补回画面，原图 Uri 与路径一个字都不留。
 * 做法取自 Android Developers 的 Bitmap 采样与 Photo Picker 文档、ExifInterface 的旋转处理。
 */
object PhotoEncoder {

    data class Photo(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
    )

    /** 长边收到 1080，JPEG q82 起步，压到 600 KB 以内；全程在内存里，不落临时文件。 */
    fun encode(context: Context, uri: Uri): Result<Photo> = runCatching {
        val resolver = context.applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IllegalStateException("打不开这张图")

        val longEdge = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longEdge / sample > VaultConfig.IMAGE_LONG_EDGE) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: throw IllegalStateException("读不出这张图")

        val rotation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
        } ?: 0f

        val turned = if (rotation == 0f) raw else {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                .also { if (it != raw) raw.recycle() }
        }

        val scale = min(
            1f,
            VaultConfig.IMAGE_LONG_EDGE.toFloat() / max(turned.width, turned.height),
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                turned,
                (turned.width * scale).toInt().coerceAtLeast(1),
                (turned.height * scale).toInt().coerceAtLeast(1),
                true,
            ).also { if (it != turned) turned.recycle() }
        } else turned

        val finalWidth = scaled.width
        val finalHeight = scaled.height
        var quality = VaultConfig.IMAGE_JPEG_QUALITY
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 8
        } while (bytes.size > VaultConfig.IMAGE_MAX_SINGLE_BYTES && quality >= 40)

        if (bytes.size > VaultConfig.IMAGE_MAX_SINGLE_BYTES) {
            val small = Bitmap.createScaledBitmap(
                scaled,
                (finalWidth * 0.7f).toInt().coerceAtLeast(1),
                (finalHeight * 0.7f).toInt().coerceAtLeast(1),
                true,
            )
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 60, out)
            bytes = out.toByteArray()
            if (small != scaled) scaled.recycle()
        }
        scaled.recycle()
        if (bytes.size > VaultConfig.IMAGE_MAX_SINGLE_BYTES) {
            throw IllegalStateException("这张图压不到上限")
        }

        Photo(bytes, finalWidth, finalHeight)
    }
}

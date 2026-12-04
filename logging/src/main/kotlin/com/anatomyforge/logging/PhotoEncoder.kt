package com.anatomyforge.logging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * 机主从相册选中的图，在手机端重编码成纯像素 JPEG。
 *
 * 一个 content Uri 只开一次流：先整份读成 ByteArray，Bitmap 与 ExifInterface
 * 都从这份字节来，云相册、文件管理器、网盘聚合来的 Uri 第二次打开失效也不会丢图。
 * 做法取自 Android Developers 的 ContentResolver 单次读取建议与 ExifInterface 的
 * InputStream 构造，Bitmap 采样、旋转与压缩沿用官方写法。
 *
 * 重编码本身就是脱敏动作：Bitmap 与 compress 不带 EXIF，GPS、设备型号、拍摄参数
 * 随这一步全部丢掉；原图 Uri、相册名与路径一个字都不留。
 * 压不下上限也收下最终那份，绝不抛掉整张图——选了就一定在列表里。
 */
object PhotoEncoder {

    data class Photo(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
    )

    fun encode(context: Context, uri: Uri): Result<Photo> = runCatching {
        val resolver = context.applicationContext.contentResolver
        // 只开一次流，但有界读取：超大原图一次性 readBytes 会把整个进程 OOM 掉。
        val source = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > VaultConfig.IMAGE_SOURCE_MAX_BYTES) {
                    throw IllegalStateException("原图太大，换一张小点的")
                }
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("打不开这张图")
        if (source.isEmpty()) throw IllegalStateException("这张图是空的")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)

        val longEdge = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longEdge / sample > VaultConfig.IMAGE_LONG_EDGE * 2) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val raw = BitmapFactory.decodeByteArray(source, 0, source.size, decodeOpts)
            ?: throw IllegalStateException("读不出这张图")

        val rotation = runCatching {
            when (ExifInterface(ByteArrayInputStream(source)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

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
        } while (bytes.size > VaultConfig.IMAGE_TARGET_BYTES && quality >= 40)

        if (bytes.size > VaultConfig.IMAGE_TARGET_BYTES) {
            val small = Bitmap.createScaledBitmap(
                scaled,
                (finalWidth * 0.75f).toInt().coerceAtLeast(1),
                (finalHeight * 0.75f).toInt().coerceAtLeast(1),
                true,
            )
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 58, out)
            bytes = out.toByteArray()
            if (small != scaled) small.recycle()
        }
        scaled.recycle()

        Photo(bytes, finalWidth, finalHeight)
    }
}

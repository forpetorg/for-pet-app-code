package com.forpet.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

object ImageHelper {
    const val JPEG_DATA_URL_PREFIX = "data:image/jpeg;base64,"
    const val DEFAULT_MAX_DIMENSION_PX = 640
    const val DEFAULT_MAX_CHARS = 95_000
    const val MAX_STORED_DATA_URL_CHARS = 130_000

    private val QUALITY_STEPS = intArrayOf(75, 60, 45, 35)
    private val DIMENSION_STEPS = intArrayOf(640, 480, 360)

    private val bitmapCache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun isValidPhotoDataUrl(dataUrl: String): Boolean {
        if (dataUrl.isEmpty()) return true
        return dataUrl.length in (JPEG_DATA_URL_PREFIX.length + 1)..MAX_STORED_DATA_URL_CHARS &&
            dataUrl.startsWith(JPEG_DATA_URL_PREFIX)
    }

    suspend fun encodeUriToJpegDataUrl(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val maxRawBytes = 20 * 1024 * 1024

            // Read the picked URI once (Android Photo Picker / cloud URIs can fail on repeated opens).
            val rawBytes = readUriBytesOnce(resolver, uri, maxRawBytes)
                ?: error("Could not read selected image. Try picking a local JPG or PNG photo.")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            val srcWidth = bounds.outWidth
            val srcHeight = bounds.outHeight
            val targetCap = maxDimensionPx.coerceAtLeast(120)

            val oriented: Bitmap = if (srcWidth > 0 && srcHeight > 0) {
                val exifOrientation = runCatching {
                    ByteArrayInputStream(rawBytes).use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    }
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(srcWidth, srcHeight, targetCap)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: error("Could not decode selected image.")
                val rotated = try {
                    applyExifOrientation(decoded, exifOrientation)
                } catch (t: Throwable) {
                    decoded.recycle()
                    throw t
                }
                if (rotated !== decoded) {
                    decoded.recycle()
                }
                rotated
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Fallback for HEIC / AVIF / modern formats that BitmapFactory cannot parse on some devices.
                val source = ImageDecoder.createSource(ByteBuffer.wrap(rawBytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = max(info.size.width, info.size.height)
                    if (maxDim > targetCap) {
                        val ratio = targetCap.toFloat() / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                error("Selected file is not a valid image.")
            }

            try {
                val dimCandidates = buildList {
                    add(targetCap)
                    for (step in DIMENSION_STEPS) {
                        if (step < targetCap) add(step)
                    }
                }.distinct()

                for (dim in dimCandidates) {
                    val scaled = scaleDownIfNeeded(oriented, dim)
                    try {
                        for (quality in QUALITY_STEPS) {
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                            val candidate = JPEG_DATA_URL_PREFIX + b64
                            if (candidate.length <= maxChars) {
                                return@runCatching candidate
                            }
                        }
                    } finally {
                        if (scaled !== oriented) {
                            scaled.recycle()
                        }
                    }
                }
                error("Photo is too large even after compression. Please pick a smaller image.")
            } finally {
                oriented.recycle()
            }
        }
    }

    suspend fun decodeDataUrl(dataUrl: String): ImageBitmap? = withContext(Dispatchers.Default) {
        if (dataUrl.isBlank()) return@withContext null
        val cacheKey = "${dataUrl.hashCode()}:${dataUrl.length}"
        bitmapCache.get(cacheKey)?.let { return@withContext it }

        val commaIdx = dataUrl.indexOf(',')
        if (!dataUrl.startsWith("data:image/") || commaIdx <= 0 || commaIdx >= dataUrl.lastIndex) {
            return@withContext null
        }
        val header = dataUrl.substring(0, commaIdx)
        if (!header.endsWith(";base64")) return@withContext null

        val imageBitmap = runCatching {
            val base64Payload = dataUrl.substring(commaIdx + 1)
            val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            bmp.asImageBitmap()
        }.getOrNull() ?: return@withContext null

        bitmapCache.put(cacheKey, imageBitmap)
        imageBitmap
    }

    private fun readUriBytesOnce(
        resolver: android.content.ContentResolver,
        uri: Uri,
        maxBytes: Int,
    ): ByteArray? {
        val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: runCatching { resolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()
            ?: return null
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                require(total <= maxBytes) { "Image file is too large (max 20 MB)." }
                out.write(buf, 0, n)
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        }
    }

    private fun computeSampleSize(width: Int, height: Int, targetMaxDim: Int): Int {
        var inSampleSize = 1
        val maxSide = max(width, height)
        while (maxSide / (inSampleSize * 2) >= targetMaxDim) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}

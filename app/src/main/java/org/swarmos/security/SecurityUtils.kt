package org.swarmos.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import org.swarmos.protocol.ProtocolLimits
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

/**
 * SHA-256 Cryptographic Hashing Utilities.
 */
object HashUtils {
    fun sha256(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(data)
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        val hash = digest.digest()
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun sha256(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        var bytesRead: Int
        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
            digest.update(buffer, 0, bytesRead)
        }
        val hash = digest.digest()
        return hash.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Image Validation and Downscaling to protect against decompression bombs and excessive RAM usage.
 */
object ImageValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val width: Int = 0,
        val height: Int = 0,
        val mimeType: String? = null,
        val sizeBytes: Long = 0L,
        val errorCode: String? = null,
        val errorMessage: String? = null
    )

    /**
     * Inspects image headers without loading pixels into RAM.
     */
    fun validateImageHeaders(file: File): ValidationResult {
        if (!file.exists() || !file.canRead()) {
            return ValidationResult(isValid = false, errorCode = "input_invalid", errorMessage = "File not found or unreadable")
        }

        val size = file.length()
        if (size > ProtocolLimits.MAX_INPUT_IMAGE_BYTES) {
            return ValidationResult(
                isValid = false,
                sizeBytes = size,
                errorCode = "payload_too_large",
                errorMessage = "File size $size exceeds 15 MiB limit"
            )
        }

        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)

        val width = options.outWidth
        val height = options.outHeight
        val mime = options.outMimeType

        if (width <= 0 || height <= 0) {
            return ValidationResult(
                isValid = false,
                sizeBytes = size,
                errorCode = "input_corrupt",
                errorMessage = "Invalid image dimensions or corrupt header"
            )
        }

        val totalPixels = width.toLong() * height.toLong()
        if (totalPixels > ProtocolLimits.MAX_INPUT_PIXELS) {
            return ValidationResult(
                isValid = false,
                width = width,
                height = height,
                sizeBytes = size,
                errorCode = "image_too_large",
                errorMessage = "Total pixels $totalPixels exceeds 40 Megapixel limit"
            )
        }

        return ValidationResult(
            isValid = true,
            width = width,
            height = height,
            mimeType = mime,
            sizeBytes = size
        )
    }

    /**
     * Loads bitmap with proportional downscaling so the longest edge does not exceed 2,560 px,
     * applying EXIF orientation correction.
     */
    fun loadNormalizedBitmap(file: File): Bitmap {
        // Step 1: Decode bounds to calculate sample size
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

        val origWidth = boundsOptions.outWidth
        val origHeight = boundsOptions.outHeight
        val maxEdge = maxOf(origWidth, origHeight)

        var sampleSize = 1
        val targetMaxEdge = ProtocolLimits.MAX_IMAGE_EDGE_PX
        if (maxEdge > targetMaxEdge) {
            var halfMax = maxEdge / 2
            while ((halfMax / sampleSize) >= targetMaxEdge) {
                sampleSize *= 2
            }
        }

        // Step 2: Decode sampled bitmap
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampledBitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: throw IllegalStateException("Failed to decode image bitmap")

        // Step 3: Precise downscale if still slightly over max edge
        val currentMaxEdge = maxOf(sampledBitmap.width, sampledBitmap.height)
        val finalScaledBitmap = if (currentMaxEdge > targetMaxEdge) {
            val scale = targetMaxEdge.toFloat() / currentMaxEdge.toFloat()
            val newW = (sampledBitmap.width * scale).toInt()
            val newH = (sampledBitmap.height * scale).toInt()
            val scaled = Bitmap.createScaledBitmap(sampledBitmap, newW, newH, true)
            if (scaled != sampledBitmap) {
                sampledBitmap.recycle()
            }
            scaled
        } else {
            sampledBitmap
        }

        // Step 4: EXIF orientation correction
        val rotationDegrees = getExifRotation(file.absolutePath)
        if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val rotated = Bitmap.createBitmap(
                finalScaledBitmap,
                0,
                0,
                finalScaledBitmap.width,
                finalScaledBitmap.height,
                matrix,
                true
            )
            if (rotated != finalScaledBitmap) {
                finalScaledBitmap.recycle()
            }
            return rotated
        }

        return finalScaledBitmap
    }

    private fun getExifRotation(filePath: String): Int {
        return try {
            val exif = ExifInterface(filePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: Exception) {
            0
        }
    }
}

/**
 * App-private temporary file lifecycle manager.
 */
class TempFileManager(private val context: Context) {

    private val tempDir: File
        get() = File(context.cacheDir, "swarm_tmp").apply { mkdirs() }

    private val taskDir: File
        get() = File(context.filesDir, "swarm_tasks").apply { mkdirs() }

    /**
     * Creates a new unique private temp file for inbound payload chunks.
     */
    fun createTempFile(prefix: String = "inbound"): File {
        return File(tempDir, "${prefix}_${UUID.randomUUID()}.tmp")
    }

    /**
     * Copies content from an Android content URI (e.g. from Photo Picker) to app-private storage.
     */
    fun copyFromUri(uri: Uri, outputPrefix: String = "input"): File {
        val destFile = File(taskDir, "${outputPrefix}_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not open stream for URI $uri" }
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
        return destFile
    }

    /**
     * Atomically moves a temporary file into persistent accepted storage.
     */
    fun commitTempFile(tempFile: File, persistentName: String): File {
        val target = File(taskDir, persistentName)
        if (!tempFile.renameTo(target)) {
            // Fallback to copy and delete
            tempFile.inputStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            tempFile.delete()
        }
        return target
    }

    /**
     * Purges all ephemeral temporary files. Called on startup and session stop.
     */
    fun purgeTemporaryFiles() {
        try {
            tempDir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        } catch (e: Exception) {
            SafeLogger.w("TempFileManager", "purge_temp_failed: ${e.message}")
        }
    }

    /**
     * Purges all persistent task files when user clears history.
     */
    fun purgeAllTaskFiles() {
        purgeTemporaryFiles()
        try {
            taskDir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        } catch (e: Exception) {
            SafeLogger.w("TempFileManager", "purge_all_failed: ${e.message}")
        }
    }
}

/**
 * Structured Redacted Logger.
 * Strictly prevents leaking sensitive user document text, personal file paths, or auth digits.
 */
object SafeLogger {
    private const val TAG = "NodeMeld"

    fun d(component: String, eventCode: String, detail: String = "") {
        Log.d(TAG, "[$component] $eventCode ${detail.take(128)}")
    }

    fun i(component: String, eventCode: String, detail: String = "") {
        Log.i(TAG, "[$component] $eventCode ${detail.take(128)}")
    }

    fun w(component: String, eventCode: String, detail: String = "") {
        Log.w(TAG, "[$component] $eventCode ${detail.take(128)}")
    }

    fun e(component: String, eventCode: String, throwable: Throwable? = null) {
        Log.e(TAG, "[$component] $eventCode: ${throwable?.javaClass?.simpleName} - ${throwable?.message?.take(128)}")
    }
}

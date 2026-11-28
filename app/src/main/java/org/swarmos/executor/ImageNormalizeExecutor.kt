package org.swarmos.executor

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.TaskTypes
import org.swarmos.protocol.ErrorCodes
import org.swarmos.security.HashUtils
import org.swarmos.security.ImageValidator
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Normalizes EXIF orientation and scales bitmaps down to bounded dimensions.
 */
class ImageNormalizeExecutor(
    private val context: Context
) : TaskExecutor {

    override val taskType: String = TaskTypes.IMAGE_NORMALIZE
    override val executorVersion: String = "NodeMeld-Norm-1.0.0"
    override val supportedScripts: List<OcrScript> = emptyList()

    override suspend fun execute(
        taskId: String,
        attemptId: String,
        inputFile: File,
        onProgress: suspend (stage: String) -> Unit
    ): ExecutorResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        try {
            onProgress("NORMALIZING_BITMAP")
            val inputHash = HashUtils.sha256(inputFile)

            val bitmap = ImageValidator.loadNormalizedBitmap(inputFile)
            val outputFile = File(context.cacheDir, "norm_${UUID.randomUUID()}.jpg")
            try {
                FileOutputStream(outputFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            } finally {
                bitmap.recycle()
            }

            val duration = System.currentTimeMillis() - startTime
            val outputBytes = outputFile.readBytes()
            val outputHash = HashUtils.sha256(outputBytes)
            val resultText = "NORMALIZED: ${outputFile.name} (${outputFile.length()} bytes, SHA-256: ${outputHash.take(16)}...)"

            ExecutorResult.Success(
                taskId = taskId,
                attemptId = attemptId,
                text = resultText,
                scriptUsed = OcrScript.LATIN,
                durationMs = duration,
                inputSha256 = inputHash,
                outputSha256 = outputHash,
                outputSizeBytes = outputBytes.size.toLong(),
                executorVersion = executorVersion
            )
        } catch (e: Exception) {
            ExecutorResult.Failure(
                taskId = taskId,
                attemptId = attemptId,
                errorCode = ErrorCodes.INPUT_CORRUPT,
                errorMessage = "Normalization failed: ${e.message}",
                isRetryable = false
            )
        }
    }
}

package org.swarmos.executor

import android.content.Context
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.TaskTypes
import org.swarmos.protocol.ErrorCodes
import org.swarmos.security.HashUtils
import org.swarmos.security.ImageValidator
import org.swarmos.security.SafeLogger
import java.io.File
import java.nio.charset.StandardCharsets

// Lightweight Google Play Services Task await extension
private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result -> continuation.resume(result) }
        addOnFailureListener { exception -> continuation.resumeWithException(exception) }
        addOnCanceledListener { continuation.cancel() }
    }

sealed class ExecutorResult {
    data class Success(
        val taskId: String,
        val attemptId: String,
        val text: String,
        val scriptUsed: OcrScript,
        val durationMs: Long,
        val inputSha256: String,
        val outputSha256: String,
        val outputSizeBytes: Long,
        val executorVersion: String
    ) : ExecutorResult()

    data class Failure(
        val taskId: String,
        val attemptId: String,
        val errorCode: String,
        val errorMessage: String,
        val isRetryable: Boolean
    ) : ExecutorResult()
}

interface TaskExecutor {
    val taskType: String
    val executorVersion: String
    val supportedScripts: List<OcrScript>

    suspend fun execute(
        taskId: String,
        attemptId: String,
        inputFile: File,
        onProgress: suspend (stage: String) -> Unit
    ): ExecutorResult
}

class ExecutorRegistry {
    private val executors = mutableMapOf<String, TaskExecutor>()

    fun register(executor: TaskExecutor) {
        executors[executor.taskType] = executor
    }

    fun get(taskType: String): TaskExecutor? = executors[taskType]

    fun getAllSupportedTaskTypes(): List<String> = executors.keys.toList()

    fun getAllExecutors(): List<TaskExecutor> = executors.values.toList()
}

/**
 * Real Bundled ML Kit Text Recognition Executor.
 * Performs deterministic, on-device OCR using bundled ML Kit models without cloud or download dependencies.
 */
class MlKitOcrExecutor(
    private val context: Context
) : TaskExecutor {

    override val taskType: String = TaskTypes.OCR_MLKIT
    override val executorVersion: String = "MLKit-Text-16.0.1"
    override val supportedScripts: List<OcrScript> = listOf(OcrScript.LATIN, OcrScript.DEVANAGARI)

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun execute(
        taskId: String,
        attemptId: String,
        inputFile: File,
        onProgress: suspend (stage: String) -> Unit
    ): ExecutorResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        try {
            onProgress("VALIDATING")
            coroutineContext.ensureActive()

            // 1. Header and dimension validation
            val validation = ImageValidator.validateImageHeaders(inputFile)
            if (!validation.isValid) {
                return@withContext ExecutorResult.Failure(
                    taskId = taskId,
                    attemptId = attemptId,
                    errorCode = validation.errorCode ?: ErrorCodes.INPUT_INVALID,
                    errorMessage = validation.errorMessage ?: "Image validation failed",
                    isRetryable = false
                )
            }

            // 2. Compute input SHA-256
            val inputHash = HashUtils.sha256(inputFile)

            onProgress("NORMALIZING")
            coroutineContext.ensureActive()

            // 3. Proportional downscaling & EXIF correction
            val normalizedBitmap = try {
                ImageValidator.loadNormalizedBitmap(inputFile)
            } catch (e: Exception) {
                SafeLogger.e("MlKitOcrExecutor", "decode_failed", e)
                return@withContext ExecutorResult.Failure(
                    taskId = taskId,
                    attemptId = attemptId,
                    errorCode = ErrorCodes.INPUT_CORRUPT,
                    errorMessage = "Failed to decode and downscale image: ${e.message}",
                    isRetryable = false
                )
            }

            onProgress("EXECUTING_OCR")
            coroutineContext.ensureActive()

            // 4. Run ML Kit Text Recognition
            val inputImage = InputImage.fromBitmap(normalizedBitmap, 0)
            val visionText = try {
                latinRecognizer.process(inputImage).await()
            } finally {
                // Free bitmap memory immediately after passing to ML Kit
                normalizedBitmap.recycle()
            }

            coroutineContext.ensureActive()
            onProgress("FINALIZING")

            // 5. Result formatting and output hash
            val extractedText = visionText.text.trim()
            val textBytes = extractedText.toByteArray(StandardCharsets.UTF_8)
            val outputHash = HashUtils.sha256(textBytes)
            val duration = System.currentTimeMillis() - startTime

            SafeLogger.i("MlKitOcrExecutor", "ocr_completed", "duration=${duration}ms, size=${textBytes.size}b")

            ExecutorResult.Success(
                taskId = taskId,
                attemptId = attemptId,
                text = extractedText,
                scriptUsed = OcrScript.LATIN,
                durationMs = duration,
                inputSha256 = inputHash,
                outputSha256 = outputHash,
                outputSizeBytes = textBytes.size.toLong(),
                executorVersion = executorVersion
            )
        } catch (e: Exception) {
            SafeLogger.e("MlKitOcrExecutor", "ocr_error", e)
            val duration = System.currentTimeMillis() - startTime
            ExecutorResult.Failure(
                taskId = taskId,
                attemptId = attemptId,
                errorCode = ErrorCodes.OCR_FAILED,
                errorMessage = e.message ?: "ML Kit OCR processing error",
                isRetryable = true
            )
        }
    }
}

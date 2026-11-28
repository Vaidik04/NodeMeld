package org.swarmos.executor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.TaskTypes
import org.swarmos.security.HashUtils
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Collapses repeated whitespace and trims empty lines from OCR output.
 */
class TextNormalizeExecutor : TaskExecutor {

    override val taskType: String = TaskTypes.TEXT_NORMALIZE
    override val executorVersion: String = "NodeMeld-TextNorm-1.0.0"
    override val supportedScripts: List<OcrScript> = listOf(OcrScript.LATIN, OcrScript.DEVANAGARI)

    override suspend fun execute(
        taskId: String,
        attemptId: String,
        inputFile: File,
        onProgress: suspend (stage: String) -> Unit
    ): ExecutorResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        val rawText = inputFile.readText(StandardCharsets.UTF_8)
        val inputHash = HashUtils.sha256(inputFile)

        onProgress("CLEANING_TEXT")
        val cleaned = rawText.lines()
            .map { it.trim().replace("\\s+".toRegex(), " ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

        val duration = System.currentTimeMillis() - startTime
        val outputBytes = cleaned.toByteArray(StandardCharsets.UTF_8)
        val outputHash = HashUtils.sha256(outputBytes)

        ExecutorResult.Success(
            taskId = taskId,
            attemptId = attemptId,
            text = cleaned,
            scriptUsed = OcrScript.LATIN,
            durationMs = duration,
            inputSha256 = inputHash,
            outputSha256 = outputHash,
            outputSizeBytes = outputBytes.size.toLong(),
            executorVersion = executorVersion
        )
    }
}

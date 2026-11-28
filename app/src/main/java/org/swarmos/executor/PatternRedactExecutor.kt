package org.swarmos.executor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.TaskTypes
import org.swarmos.security.HashUtils
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Masks common email, phone, and numeric-card patterns with regex placeholders.
 */
class PatternRedactExecutor : TaskExecutor {

    override val taskType: String = TaskTypes.PATTERN_REDACT
    override val executorVersion: String = "NodeMeld-Redact-1.0.0"
    override val supportedScripts: List<OcrScript> = listOf(OcrScript.LATIN)

    private val emailPattern = "[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,6}".toRegex()
    private val phonePattern = "\\b(?:\\+?\\d{1,3}[- ]?)?\\(?\\d{3}\\)?[- ]?\\d{3}[- ]?\\d{4}\\b".toRegex()
    private val cardPattern = "\\b(?:\\d[ -]*?){13,16}\\b".toRegex()

    override suspend fun execute(
        taskId: String,
        attemptId: String,
        inputFile: File,
        onProgress: suspend (stage: String) -> Unit
    ): ExecutorResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        val rawText = inputFile.readText(StandardCharsets.UTF_8)
        val inputHash = HashUtils.sha256(inputFile)

        onProgress("APPLYING_REDACTION")
        var redacted = rawText
        redacted = emailPattern.replace(redacted, "[REDACTED_EMAIL]")
        redacted = phonePattern.replace(redacted, "[REDACTED_PHONE]")
        redacted = cardPattern.replace(redacted, "[REDACTED_NUMERIC_ID]")

        val duration = System.currentTimeMillis() - startTime
        val outputBytes = redacted.toByteArray(StandardCharsets.UTF_8)
        val outputHash = HashUtils.sha256(outputBytes)

        ExecutorResult.Success(
            taskId = taskId,
            attemptId = attemptId,
            text = redacted,
            scriptUsed = OcrScript.LATIN,
            durationMs = duration,
            inputSha256 = inputHash,
            outputSha256 = outputHash,
            outputSizeBytes = outputBytes.size.toLong(),
            executorVersion = executorVersion
        )
    }
}

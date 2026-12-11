package com.example.ai

import android.util.Log
import com.example.data.model.MissedCallTask
import com.example.data.model.PriorityLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiCallbackRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class CallbackAiAnalysis(
    val recommendedPriority: PriorityLevel,
    val recommendedSnoozeMinutes: Int,
    val reason: String,
    val smsDraft: String,
    val talkingPoints: List<String>,
)

data class DraftReplyOption(
    val styleLabel: String,
    val message: String,
)

data class ParsedReminderDraft(
    val callerName: String,
    val phoneNumber: String,
    val callerContext: String,
    val priority: PriorityLevel,
    val snoozeMinutes: Int,
)

data class TriageItemRecommendation(
    val taskId: Long,
    val callerLabel: String,
    val suggestedPriority: PriorityLevel,
    val suggestedSnoozeMinutes: Int,
    val rationale: String,
)

class AiCallbackRepository {

    private val systemPrompt = content {
        text(
            "You are CallBack AI, a concise personal call-management assistant. " +
                "Help users triage missed calls, set practical priority levels and snooze intervals, " +
                "and draft polite, clear callback text messages and call prep talking points."
        )
    }

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "recommendedPriority" to Schema.enumeration(
                values = listOf("URGENT", "HIGH", "NORMAL", "LOW"),
                description = "Recommended callback priority level"
            ),
            "recommendedSnoozeMinutes" to Schema.integer(
                description = "Suggested snooze or callback delay in minutes (e.g. 5, 15, 30, 60, 180)"
            ),
            "reason" to Schema.string(
                description = "Brief 1-2 sentence rationale for the priority and timing"
            ),
            "smsDraft" to Schema.string(
                description = "Short polite SMS message the user can send right now"
            ),
            "talkingPoints" to Schema.array(
                items = Schema.string(),
                description = "3 concise callback preparation bullet points"
            )
        )
    )

    private val replyDraftsSchema = Schema.obj(
        properties = mapOf(
            "drafts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "styleLabel" to Schema.string(description = "Short tone label such as Quick & Polite, Professional, or Reschedule"),
                        "message" to Schema.string(description = "Ready-to-send SMS reply text")
                    )
                ),
                description = "Exactly 3 distinct SMS callback reply drafts"
            )
        )
    )

    private val naturalReminderSchema = Schema.obj(
        properties = mapOf(
            "callerName" to Schema.string(description = "Extracted caller or organization name, empty if none"),
            "phoneNumber" to Schema.string(description = "Extracted phone number if provided, otherwise empty string"),
            "callerContext" to Schema.string(description = "Topic or reason for the callback"),
            "priority" to Schema.enumeration(
                values = listOf("URGENT", "HIGH", "NORMAL", "LOW"),
                description = "Priority inferred from urgency cues"
            ),
            "snoozeMinutes" to Schema.integer(
                description = "Delay in minutes before reminder notification fires, minimum 1"
            )
        )
    )

    private val batchTriageSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "taskId" to Schema.integer(description = "Matching taskId from input"),
                        "callerLabel" to Schema.string(description = "Caller display name"),
                        "suggestedPriority" to Schema.enumeration(
                            values = listOf("URGENT", "HIGH", "NORMAL", "LOW"),
                            description = "Suggested priority"
                        ),
                        "suggestedSnoozeMinutes" to Schema.integer(
                            description = "Suggested callback snooze window in minutes"
                        ),
                        "rationale" to Schema.string(
                            description = "One-sentence explanation of why to handle in this order"
                        )
                    )
                ),
                description = "Ordered list of triaged missed call recommendations"
            )
        )
    )

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPrompt,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryAnalysisModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, analysisSchema)
    }
    private val fallbackAnalysisModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, analysisSchema)
    }

    private val primaryRepliesModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, replyDraftsSchema)
    }
    private val fallbackRepliesModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, replyDraftsSchema)
    }

    private val primaryParserModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, naturalReminderSchema)
    }
    private val fallbackParserModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, naturalReminderSchema)
    }

    private val primaryTriageModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, batchTriageSchema, maxTokens = 8192)
    }
    private val fallbackTriageModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, batchTriageSchema, maxTokens = 8192)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
    ): String {
        suspend fun execute(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { execute(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallback) }
    }

    suspend fun analyzeMissedCall(task: MissedCallTask): CallbackAiAnalysis {
        val elapsedMinutes = ((System.currentTimeMillis() - task.missedAtMillis) / 60_000L).coerceAtLeast(0)
        val prompt = buildString {
            appendLine("Analyze this missed call and recommend priority, snooze interval, SMS draft, and prep talking points.")
            appendLine("Caller: ${task.displayCaller}")
            appendLine("Phone: ${task.phoneNumber}")
            appendLine("Minutes since missed: $elapsedMinutes")
            appendLine("Current priority: ${task.priority.name}")
            appendLine("Times snoozed so far: ${task.snoozeCount}")
            appendLine("User context/notes: ${task.callerContext.ifBlank { "None provided" }}")
        }

        val jsonText = streamJsonWithFallback(primaryAnalysisModel, fallbackAnalysisModel, prompt)
        require(jsonText.isNotBlank()) { "AI returned an empty analysis response." }

        val json = JSONObject(jsonText)
        val priority = PriorityLevel.fromName(json.optString("recommendedPriority"))
        val snoozeMins = json.optInt("recommendedSnoozeMinutes", priority.defaultSnoozeMinutes)
            .coerceIn(1, 1440)
        val reason = json.optString("reason")
        val smsDraft = json.optString("smsDraft")
        val pointsArray = json.optJSONArray("talkingPoints")
        val talkingPoints = if (pointsArray != null) {
            (0 until pointsArray.length()).mapNotNull { idx ->
                pointsArray.optString(idx).takeIf { it.isNotBlank() }
            }
        } else {
            emptyList()
        }

        return CallbackAiAnalysis(
            recommendedPriority = priority,
            recommendedSnoozeMinutes = snoozeMins,
            reason = reason,
            smsDraft = smsDraft,
            talkingPoints = talkingPoints,
        )
    }

    suspend fun draftCallbackReplies(
        callerLabel: String,
        contextNote: String,
        requestedTone: String,
    ): List<DraftReplyOption> {
        val prompt = buildString {
            appendLine("Generate 3 short, natural SMS reply options for a missed call I cannot answer right away.")
            appendLine("Caller: $callerLabel")
            appendLine("Topic/Context: ${contextNote.ifBlank { "General missed call follow-up" }}")
            appendLine("Preferred tone focus: $requestedTone")
        }

        val jsonText = streamJsonWithFallback(primaryRepliesModel, fallbackRepliesModel, prompt)
        require(jsonText.isNotBlank()) { "AI returned empty reply drafts." }

        val json = JSONObject(jsonText)
        val array = json.getJSONArray("drafts")
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            DraftReplyOption(
                styleLabel = obj.optString("styleLabel", "Option ${i + 1}"),
                message = obj.optString("message", ""),
            )
        }.filter { it.message.isNotBlank() }
    }

    suspend fun parseNaturalLanguageReminder(input: String): ParsedReminderDraft {
        val prompt = "Parse this missed call reminder request into structured fields: \"$input\""
        val jsonText = streamJsonWithFallback(primaryParserModel, fallbackParserModel, prompt)
        require(jsonText.isNotBlank()) { "AI could not parse reminder details." }

        val json = JSONObject(jsonText)
        return ParsedReminderDraft(
            callerName = json.optString("callerName", "").trim(),
            phoneNumber = json.optString("phoneNumber", "").trim(),
            callerContext = json.optString("callerContext", input.trim()).trim(),
            priority = PriorityLevel.fromName(json.optString("priority")),
            snoozeMinutes = json.optInt("snoozeMinutes", 15).coerceIn(1, 10_080),
        )
    }

    suspend fun batchTriageQueue(tasks: List<MissedCallTask>): List<TriageItemRecommendation> {
        val summaryLines = tasks.take(15).joinToString("\n") { task ->
            val minsAgo = ((System.currentTimeMillis() - task.missedAtMillis) / 60_000L).coerceAtLeast(0)
            "- taskId=${task.id}, caller=${task.displayCaller}, phone=${task.phoneNumber}, " +
                "missedMinutesAgo=$minsAgo, currentPriority=${task.priority.name}, " +
                "snoozeCount=${task.snoozeCount}, notes=${task.callerContext.ifBlank { "none" }}"
        }

        val prompt = buildString {
            appendLine("Triage and prioritize these missed call tasks into the optimal callback order.")
            appendLine(summaryLines)
        }

        val jsonText = streamJsonWithFallback(primaryTriageModel, fallbackTriageModel, prompt)
        require(jsonText.isNotBlank()) { "AI returned an empty triage plan." }

        val json = JSONObject(jsonText)
        val array = json.getJSONArray("items")
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            TriageItemRecommendation(
                taskId = obj.optLong("taskId"),
                callerLabel = obj.optString("callerLabel"),
                suggestedPriority = PriorityLevel.fromName(obj.optString("suggestedPriority")),
                suggestedSnoozeMinutes = obj.optInt("suggestedSnoozeMinutes", 15).coerceIn(1, 1440),
                rationale = obj.optString("rationale"),
            )
        }
    }
}

package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiListingDraft
import com.example.data.model.ItemCondition
import com.example.data.model.MarketplaceCategory
import com.example.data.model.VisualSearchResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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

private const val TAG = "ReLoopAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_EDIT_TIMEOUT_MS = 60_000L
private const val MAX_IMAGE_DIM = 1024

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
    "deadline exceeded"
)

class ReLoopAiRepository {

    private val listingDraftSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise, appealing marketplace listing title under 80 chars"),
            "category" to Schema.enumeration(
                values = listOf("FASHION", "TECH", "FOOD_RESCUE", "FREECYCLE"),
                description = "Best matching marketplace category"
            ),
            "brand" to Schema.string(description = "Detected or likely brand/maker name, or Unbranded"),
            "color" to Schema.string(description = "Primary color or finish"),
            "condition" to Schema.enumeration(
                values = listOf("LIKE_NEW", "GENTLY_USED", "REFURBISHED_A", "FREE_SHARE", "SURPLUS_BAG"),
                description = "Standardized condition grade"
            ),
            "suggestedPriceUsd" to Schema.double(description = "Competitive second-hand price in USD (0 if FREECYCLE)"),
            "originalRetailUsd" to Schema.double(description = "Estimated original retail price in USD"),
            "priceReasoning" to Schema.string(description = "Short 1-sentence pricing rationale based on comparable second-hand value"),
            "description" to Schema.string(description = "Helpful 2-3 sentence buyer-ready listing description highlighting details and sustainability"),
            "co2SavedKg" to Schema.double(description = "Estimated kg of CO2 saved by buying pre-owned or rescuing instead of buying new"),
            "waterSavedLiters" to Schema.double(description = "Estimated liters of water conserved")
        )
    )

    private val visualSearchSchema = Schema.obj(
        properties = mapOf(
            "itemSummary" to Schema.string(description = "Short description of the item shown in the query photo"),
            "category" to Schema.enumeration(
                values = listOf("FASHION", "TECH", "FOOD_RESCUE", "FREECYCLE"),
                description = "Best matching marketplace category"
            ),
            "keywords" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 concise search keywords for matching second-hand items"
            ),
            "color" to Schema.string(description = "Dominant color"),
            "estimatedResaleUsd" to Schema.double(description = "Typical second-hand price in USD")
        )
    )

    private fun listingConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = listingDraftSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun visualSearchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = visualSearchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryListingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = listingConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackListingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = listingConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primarySearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = visualSearchConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = visualSearchConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageCleanupModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun downscaleForAi(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val maxSide = maxOf(width, height)
        if (maxSide <= MAX_IMAGE_DIM) return source
        val scale = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    suspend fun generateListingFromPhoto(bitmap: Bitmap): AiListingDraft {
        val scaled = downscaleForAi(bitmap)
        val prompt = content {
            image(scaled)
            text(
                "You are an expert circular-economy marketplace merchandiser and pricing analyst. " +
                    "Inspect this single photo and produce an accurate second-hand listing draft, competitive resale price estimate, " +
                    "original retail estimate, condition grade, and realistic CO2/water savings vs buying new. " +
                    "If this looks like bakery/cafe/surplus food, choose FOOD_RESCUE and SURPLUS_BAG with 50-70% discount. " +
                    "If this looks like electronics/audio/gadgets, choose TECH and REFURBISHED_A or LIKE_NEW. " +
                    "If this looks like apparel/shoes/bags, choose FASHION."
            )
        }

        val jsonString = runWithFallback(primaryListingModel, fallbackListingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty listing analysis.")
        }

        val obj = JSONObject(jsonString)
        val category = MarketplaceCategory.fromRaw(obj.optString("category"))
        val condition = ItemCondition.fromRaw(obj.optString("condition"))
        val suggestedPrice = obj.optDouble("suggestedPriceUsd", 25.0).coerceIn(0.0, 50000.0)
        val retailPrice = obj.optDouble("originalRetailUsd", (suggestedPrice * 2.5).coerceAtLeast(suggestedPrice))
            .coerceIn(0.0, 100000.0)

        return AiListingDraft(
            title = obj.optString("title").ifBlank { "Pre-Owned Item" }.take(120),
            category = category,
            brand = obj.optString("brand").ifBlank { "Unbranded" }.take(60),
            color = obj.optString("color").ifBlank { "Neutral" }.take(40),
            condition = condition,
            suggestedPriceUsd = suggestedPrice,
            originalRetailUsd = retailPrice,
            priceReasoning = obj.optString("priceReasoning")
                .ifBlank { "Priced competitively against comparable pre-owned listings." },
            description = obj.optString("description")
                .ifBlank { "Carefully kept second-hand item ready for its next chapter." }
                .take(800),
            co2SavedKg = obj.optDouble("co2SavedKg", category.defaultCo2Kg).coerceIn(0.0, 10000.0),
            waterSavedLiters = obj.optDouble("waterSavedLiters", category.defaultWaterLiters).coerceIn(0.0, 100000.0)
        )
    }

    suspend fun analyzeVisualSearchQuery(bitmap: Bitmap): VisualSearchResult {
        val scaled = downscaleForAi(bitmap)
        val prompt = content {
            image(scaled)
            text(
                "Identify the main item in this photo for a visual second-hand thrift search. " +
                    "Return a short item summary, best marketplace category, dominant color, estimated resale price in USD, " +
                    "and 3-6 concise lowercase search keywords."
            )
        }

        val jsonString = runWithFallback(primarySearchModel, fallbackSearchModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Visual search returned an empty response.")
        }

        val obj = JSONObject(jsonString)
        val keywordsJson = obj.optJSONArray("keywords")
        val keywords = buildList {
            if (keywordsJson != null) {
                for (i in 0 until keywordsJson.length()) {
                    val kw = keywordsJson.optString(i).trim()
                    if (kw.isNotEmpty()) add(kw)
                }
            }
        }

        return VisualSearchResult(
            itemSummary = obj.optString("itemSummary").ifBlank { "Second-hand item match" },
            category = MarketplaceCategory.fromRaw(obj.optString("category")),
            keywords = keywords,
            color = obj.optString("color").ifBlank { "Any" },
            estimatedResaleUsd = obj.optDouble("estimatedResaleUsd", 30.0).coerceAtLeast(0.0)
        )
    }

    suspend fun cleanItemBackground(bitmap: Bitmap): Bitmap {
        val scaled = downscaleForAi(bitmap)
        return withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
            val response = imageCleanupModel.generateContent(
                content {
                    image(scaled)
                    text(
                        "Keep the exact main product intact without altering its shape, color, or wear, " +
                            "and replace the messy surroundings with a clean, soft warm-linen minimalist studio backdrop " +
                            "with natural diffused daylight."
                    )
                }
            )
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("AI background cleanup did not return an edited image.")
        }
    }
}

package com.clothesapp.ui.home

/** Frontend integration port. C adapts these UI DTOs to shared domain use cases. */
data class OutfitGarment(
    val id: String, val name: String, val slot: String,
    val available: Boolean = true, val imageUri: String? = null,
)
data class OutfitConditions(
    val event: String = "日常", val city: String = "", val date: String = "",
    val temperature: String = "", val weather: String = "", val requirements: String = "",
    val setting: String = "MIXED", val dressCode: String = "",
)
data class OutfitProposal(val items: List<OutfitGarment>, val reason: String, val tips: List<String> = emptyList())
data class Recommendation(val outfits: List<OutfitProposal>, val issues: List<String> = emptyList())
data class WeatherInfo(val city: String, val date: String, val temperature: String, val condition: String, val updatedAt: String)
data class PreviewRequest(val draftId: String, val revision: Int, val photo: String, val items: List<OutfitGarment>, val idempotencyKey: String)
enum class JobStatus { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }
data class PreviewImage(val uri: String? = null, val resource: Int? = null, val demo: Boolean = false)
data class TryOnJob(
    val id: String, val draftId: String, val revision: Int, val status: JobStatus,
    val garmentIds: List<String> = emptyList(), val image: PreviewImage? = null,
    val message: String? = null, val retryable: Boolean = true, val pollAfterMs: Long = 1000,
)
data class UploadPolicy(val provider: String, val purpose: String, val retention: String)
interface OutfitActions {
    val demo: Boolean
    val uploadPolicy: UploadPolicy
    suspend fun candidates(): List<OutfitGarment>
    suspend fun recommend(input: OutfitConditions, lockedIds: Set<String>, excludedIds: Set<String>): Recommendation
    suspend fun getWeather(city: String, date: String): WeatherInfo
    suspend fun createTryOnJob(request: PreviewRequest): TryOnJob
    suspend fun getTryOnJob(id: String): TryOnJob
    suspend fun cancelTryOnJob(id: String)
    suspend fun saveOutfit(key: String, items: List<OutfitGarment>, conditions: OutfitConditions)
    suspend fun recordWear(key: String, items: List<OutfitGarment>, wornDate: String, feedback: String, remember: Boolean)
    suspend fun savePreview(job: TryOnJob): String
    suspend fun deletePreview(job: TryOnJob, savedUri: String?)
}

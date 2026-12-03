package com.clothesapp.ui.home

import com.clothesapp.R
import kotlinx.coroutines.delay

/** Explicit fixtures, never an AI provider or production persistence implementation. */
class DemoOutfitActions : OutfitActions {
    enum class Scenario { NORMAL, EMPTY, OFFLINE, CONFLICT, PREVIEW_FAILURE, PARTIAL, SAVE_FAILURE }
    var scenario = Scenario.NORMAL
    override val demo = true
    override val uploadPolicy = UploadPolicy("本地联调替身", "不上传本人照片；显示内置示意图以验证前端", "本人照片仅引用本机 URI；演示记录在进程退出时清除")
    private val clothes = listOf(
        OutfitGarment("shirt", "浅蓝宽松衬衫", "TOP"), OutfitGarment("tee", "白色 T 恤", "TOP"),
        OutfitGarment("trousers", "黑色长裤", "BOTTOM"), OutfitGarment("jeans", "蓝色牛仔裤", "BOTTOM"),
        OutfitGarment("dress", "米色连衣裙", "DRESS"), OutfitGarment("coat", "卡其风衣", "OUTERWEAR"),
        OutfitGarment("jacket", "轻薄夹克", "OUTERWEAR"), OutfitGarment("shoes", "白色运动鞋", "SHOES"),
        OutfitGarment("loafers", "黑色乐福鞋", "SHOES"), OutfitGarment("scarf", "围巾", "ACCESSORY"))
    data class Favorite(val items: List<OutfitGarment>, val conditions: OutfitConditions)
    data class Wear(val items: List<OutfitGarment>, val date: String, val feedback: String, val remember: Boolean)
    val favorites = mutableMapOf<String, Favorite>()
    val wears = mutableMapOf<String, Wear>()
    private val jobs = mutableMapOf<String, TryOnJob>()
    override suspend fun candidates(): List<OutfitGarment> { delay(120); return if (scenario == Scenario.EMPTY) clothes.filter { it.slot == "TOP" } else clothes }
    override suspend fun recommend(input: OutfitConditions, lockedIds: Set<String>, excludedIds: Set<String>): Recommendation {
        delay(350)
        if (scenario == Scenario.OFFLINE) error("网络不可用，请手动搭配或重试。")
        if (scenario == Scenario.CONFLICT) return Recommendation(emptyList(), listOf("当前锁定与场合条件无法同时满足，请解除部分锁定。"))
        val candidates = candidates().filter { it.id !in excludedIds }
        val locks = candidates.filter { it.id in lockedIds }
        val groups = candidates.groupBy { it.slot }
        val bases = (groups["TOP"].orEmpty().flatMap { top -> groups["BOTTOM"].orEmpty().map { bottom -> listOf(top, bottom) } } + groups["DRESS"].orEmpty().map { listOf(it) })
        val outfits = bases.map { base ->
            val extras = listOf("OUTERWEAR", "SHOES", "ACCESSORY").mapNotNull { slot ->
                locks.find { it.slot == slot } ?: if (slot == "SHOES") groups[slot]?.firstOrNull() else null
            }
            base + extras
        }.filter { outfit -> lockedIds.all { id -> outfit.any { it.id == id } } }.take(2)
        return Recommendation(outfits.map { OutfitProposal(it, "联调示例：使用可穿衣物，保留指定和锁定单品。", listOf("场合：${input.event}；真实个性化理由由 C 的推荐用例提供。")) }, if (outfits.isEmpty()) listOf("衣物不足或锁定条件冲突；请补充下装、连衣裙或调整锁定。") else emptyList())
    }
    override suspend fun getWeather(city: String, date: String): WeatherInfo { delay(250); error("演示模式未接天气服务，请手动填写天气。") }
    override suspend fun createTryOnJob(request: PreviewRequest): TryOnJob {
        delay(200)
        if (scenario == Scenario.OFFLINE) error("预览提交失败。可用同一请求安全重试。")
        return jobs.getOrPut(request.idempotencyKey) {
            TryOnJob(request.idempotencyKey, request.draftId, request.revision, JobStatus.QUEUED, request.items.map { it.id })
        }
    }
    override suspend fun getTryOnJob(id: String): TryOnJob {
        delay(200)
        val old = jobs.getValue(id)
        val next = when (old.status) {
            JobStatus.QUEUED -> old.copy(status = JobStatus.RUNNING)
            JobStatus.RUNNING -> if (scenario == Scenario.PREVIEW_FAILURE) old.copy(status = JobStatus.FAILED, message = "模拟生成超时，请重试。") else old.copy(
                status = JobStatus.SUCCEEDED,
                garmentIds = if (scenario == Scenario.PARTIAL) old.garmentIds.take(1) else old.garmentIds,
                image = PreviewImage(resource = R.drawable.demo_try_on, demo = true))
            else -> old
        }
        jobs[id] = next
        return next
    }
    override suspend fun cancelTryOnJob(id: String) { jobs[id]?.let { jobs[id] = it.copy(status = JobStatus.CANCELLED, image = null) } }
    private suspend fun saving() { delay(150); if (scenario == Scenario.SAVE_FAILURE) error("模拟保存失败，请重试；原方案仍然保留。") }
    override suspend fun saveOutfit(key: String, items: List<OutfitGarment>, conditions: OutfitConditions) { saving(); favorites[key] = Favorite(items.toList(), conditions) }
    override suspend fun recordWear(key: String, items: List<OutfitGarment>, wornDate: String, feedback: String, remember: Boolean) { saving(); wears[key] = Wear(items.toList(), wornDate, feedback, remember) }
    override suspend fun savePreview(job: TryOnJob): String { saving(); return "demo-saved:${job.id}" }
    override suspend fun deletePreview(job: TryOnJob, savedUri: String?) { saving(); cancelTryOnJob(job.id) }
}

package com.clothesapp.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

data class HomeState(
    val candidates: List<OutfitGarment> = emptyList(), val loadingWardrobe: Boolean = false,
    val conditions: OutfitConditions = OutfitConditions(), val options: List<OutfitProposal> = emptyList(),
    val selected: OutfitProposal? = null, val selectedFor: OutfitConditions? = null, val locked: Set<String> = emptySet(),
    val recommending: Boolean = false, val weatherLoading: Boolean = false, val weatherUpdated: String? = null,
    val issues: List<String> = emptyList(), val message: String? = null,
    val revision: Int = 0, val photo: String? = null,
    val preview: TryOnJob? = null, val previewBusy: Boolean = false, val previewError: String? = null,
    val previewSavedUri: String? = null, val savingPreview: Boolean = false, val deletingPreview: Boolean = false,
    val savingFavorite: Boolean = false, val favoriteSaved: Boolean = false,
    val recordingWear: Boolean = false, val wearRecorded: Boolean = false,
)
class HomeViewModel(
    val actions: OutfitActions = DemoOutfitActions(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel() {
    companion object {
        fun factory(actions: OutfitActions): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(HomeViewModel::class.java))
                @Suppress("UNCHECKED_CAST")
                return HomeViewModel(actions) as T
            }
        }
    }
    var state by mutableStateOf(HomeState())
        private set
    val today get() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
    private val draftId = UUID.randomUUID().toString()
    private var previewEpoch = 0
    private var requestEpoch = 0
    private var weatherEpoch = 0
    private var previewTask: Job? = null
    private var recommendationTask: Job? = null
    private var request: PreviewRequest? = null
    private var selectedConditions = OutfitConditions()
    private var favoriteKey = UUID.randomUUID().toString()
    private var wearKey = UUID.randomUUID().toString()
    init { refreshWardrobe() }
    private fun errorText(error: Throwable) = error.message ?: "操作失败，请重试。"
    fun dismissMessage() { state = state.copy(message = null) }
    fun editConditions(value: OutfitConditions) {
        requestEpoch++; recommendationTask?.cancel(); weatherEpoch++
        state = state.copy(conditions = value, options = emptyList(), recommending = false, weatherLoading = false, weatherUpdated = null)
    }
    fun refreshWardrobe() {
        if (state.loadingWardrobe) return
        scope.launch {
            state = state.copy(loadingWardrobe = true)
            try {
                val items = actions.candidates().filter { it.available }.distinctBy { it.id }
                state = state.copy(candidates = items, loadingWardrobe = false, locked = state.locked.intersect(items.map { it.id }.toSet()))
                if (state.selected?.items?.any { item -> items.none { it.id == item.id } } == true) {
                    invalidatePreview()
                    state = state.copy(selected = null, options = emptyList(), locked = emptySet(), favoriteSaved = false, wearRecorded = false, message = "原方案包含已不可穿或删除的衣物，请重新搭配。")
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { state = state.copy(loadingWardrobe = false, message = errorText(e)) }
        }
    }
    fun weather() {
        val input = state.conditions
        if (input.city.isBlank() || !validDate(input.date)) { state = state.copy(message = "查询天气需要城市与有效日期 YYYY-MM-DD。"); return }
        val token = ++weatherEpoch
        state = state.copy(weatherLoading = true)
        scope.launch {
            try {
                val result = actions.getWeather(input.city.trim(), input.date)
                if (token == weatherEpoch) {
                    editConditions(state.conditions.copy(temperature = result.temperature, weather = result.condition))
                    state = state.copy(weatherUpdated = result.updatedAt)
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (token == weatherEpoch) state = state.copy(weatherLoading = false, message = "${errorText(e)} 可手动继续。")
            }
        }
    }
    private fun validDate(value: String): Boolean {
        val position = java.text.ParsePosition(0)
        return value.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(value, position) != null && position.index == value.length
    }
    private fun valid(items: List<OutfitGarment>): Boolean {
        val slots = items.map { it.slot }
        return items.isNotEmpty() && items.all { item -> state.candidates.any { it.id == item.id && it.slot == item.slot } } && items.map { it.id }.distinct().size == items.size && slots.distinct().size == slots.size &&
            (("DRESS" in slots && "TOP" !in slots && "BOTTOM" !in slots) || ("DRESS" !in slots && "TOP" in slots && "BOTTOM" in slots))
    }
    fun recommend(replaceId: String? = null) {
        if (state.recommending || state.loadingWardrobe) return
        val input = state.conditions
        if ((input.date.isNotBlank() && !validDate(input.date)) || (input.temperature.isNotBlank() && input.temperature.toDoubleOrNull()?.isFinite() != true)) {
            state = state.copy(message = "请检查日期（YYYY-MM-DD）与温度格式。"); return
        }
        val previous = state.selected?.items.orEmpty()
        if (replaceId != null && (replaceId in state.locked || previous.none { it.id == replaceId })) return
        val locks = if (replaceId != null) previous.filter { it.id != replaceId }.map { it.id }.toSet() else state.locked
        val excluded = setOfNotNull(replaceId)
        val token = ++requestEpoch
        state = state.copy(recommending = true, issues = emptyList(), message = null)
        recommendationTask = scope.launch {
            try {
                val result = actions.recommend(input.copy(event = input.event.ifBlank { "日常" }), locks, excluded)
                if (token != requestEpoch) return@launch
                val accepted = result.outfits.filter { proposal -> valid(proposal.items) && locks.all { id -> proposal.items.any { it.id == id } } && proposal.items.none { it.id in excluded } }.take(2)
                state = state.copy(recommending = false, options = accepted, issues = if (accepted.isEmpty()) result.issues.ifEmpty { listOf("没有满足条件的有效方案，请调整锁定、补充衣物或手动搭配。") } else result.issues)
                if (accepted.isNotEmpty()) applyProposal(accepted.first(), input)
            } catch (e: CancellationException) { throw e } catch (e: Exception) { if (token == requestEpoch) state = state.copy(recommending = false, issues = listOf(errorText(e))) }
        }
    }
    fun cancelRecommendation() { requestEpoch++; recommendationTask?.cancel(); state = state.copy(recommending = false) }
    fun select(proposal: OutfitProposal) {
        if (!valid(proposal.items) || !state.locked.all { id -> proposal.items.any { it.id == id } }) { state = state.copy(message = "方案不可用或与锁定冲突。"); return }
        cancelRecommendation(); applyProposal(proposal, state.conditions)
    }
    private fun applyProposal(proposal: OutfitProposal, conditions: OutfitConditions) {
        if (state.selected?.items?.map { it.id }?.toSet() == proposal.items.map { it.id }.toSet() && selectedConditions == conditions) {
            state = state.copy(selected = proposal); return
        }
        invalidatePreview()
        selectedConditions = conditions
        favoriteKey = UUID.randomUUID().toString(); wearKey = UUID.randomUUID().toString()
        state = state.copy(selectedFor = conditions, selected = proposal.copy(items = proposal.items.sortedBy { when (it.slot) { "TOP", "DRESS" -> 0; "OUTERWEAR" -> 1; "BOTTOM" -> 2; "SHOES" -> 3; else -> 4 } }), revision = state.revision + 1, favoriteSaved = false, wearRecorded = false, savingFavorite = false, recordingWear = false)
    }
    fun toggleLock(id: String) {
        if (state.candidates.none { it.id == id }) return
        cancelRecommendation()
        state = state.copy(locked = if (id in state.locked) state.locked - id else state.locked + id)
    }
    fun manual(ids: Set<String>): Boolean {
        val items = state.candidates.filter { it.id in ids }
        if (items.size != ids.size || !valid(items) || !ids.containsAll(state.locked)) { state = state.copy(message = "请选择上装加下装或单件连衣裙，保留锁定单品，每个部位最多一件。"); return false }
        cancelRecommendation(); applyProposal(OutfitProposal(items, "你手动选择的搭配。", listOf("请结合实际天气与穿着舒适度确认。")), state.conditions); return true
    }
    fun addLayer(id: String) {
        val item = state.candidates.find { it.id == id && it.slot == "OUTERWEAR" } ?: return
        manual((state.selected?.items.orEmpty().filter { it.slot != "OUTERWEAR" }.map { it.id } + item.id).toSet())
    }
    fun removeLayer(id: String) {
        if (id in state.locked) { state = state.copy(message = "请先解除此层的锁定。"); return }
        manual(state.selected?.items.orEmpty().filter { it.id != id }.map { it.id }.toSet())
    }
    private fun invalidatePreview() {
        previewEpoch++; previewTask?.cancel(); request = null
        val job = state.preview
        if (job != null && job.status in listOf(JobStatus.QUEUED, JobStatus.RUNNING)) scope.launch { runCatching { actions.cancelTryOnJob(job.id) } }
        state = state.copy(preview = null, previewBusy = false, previewError = null, previewSavedUri = null, savingPreview = false, deletingPreview = false)
    }
    fun choosePhoto(uri: String) { invalidatePreview(); state = state.copy(photo = uri, revision = state.revision + 1) }
    fun removePhoto() { invalidatePreview(); state = state.copy(photo = null, revision = state.revision + 1) }
    fun previewItems(): List<OutfitGarment> = state.selected?.items.orEmpty().filter { it.slot in setOf("TOP", "BOTTOM", "DRESS") }
    fun startPreview(retryTransport: Boolean = false) {
        if (state.previewBusy || state.deletingPreview) return
        val photo = state.photo ?: run { state = state.copy(message = "请先选择本人照片。"); return }
        val items = previewItems()
        if (!valid(items)) { state = state.copy(message = "当前搭配缺少可预览的基础组合。"); return }
        // Outerwear is deliberately excluded until C validates layered try-on support.
        val pending = if (retryTransport) request else null
        val current = pending?.takeIf { it.revision == state.revision && it.photo == photo } ?: PreviewRequest(draftId, state.revision, photo, items, UUID.randomUUID().toString())
        request = current
        val token = ++previewEpoch
        state = state.copy(previewBusy = true, previewError = null, preview = null, previewSavedUri = null)
        previewTask = scope.launch {
            try {
                withTimeout(90_000) {
                    var job = actions.createTryOnJob(current)
                    if (token != previewEpoch) { withContext(NonCancellable) { runCatching { actions.cancelTryOnJob(job.id) } }; return@withTimeout }
                    val jobId = job.id
                    while (true) {
                        if (token != previewEpoch || current.revision != state.revision) return@withTimeout
                        check(job.id == jobId && job.draftId == current.draftId && job.revision == current.revision) { "预览响应与当前搭配不匹配，请重试。" }
                        if (job.status == JobStatus.SUCCEEDED) {
                            check(job.image != null && job.garmentIds.isNotEmpty() && job.garmentIds.distinct().size == job.garmentIds.size && job.garmentIds.all { id -> current.items.any { it.id == id } }) { "预览结果缺少有效图片或包含不匹配单品。" }
                        }
                        state = state.copy(preview = job)
                        if (job.status !in listOf(JobStatus.QUEUED, JobStatus.RUNNING)) {
                            state = state.copy(previewBusy = false, previewError = if (job.status == JobStatus.FAILED) job.message ?: "预览失败" else null)
                            request = null; break
                        }
                        delay(job.pollAfterMs.coerceIn(500, 10_000))
                        job = actions.getTryOnJob(jobId)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                if (token == previewEpoch) { state = state.copy(previewBusy = false, previewError = "等待超时，可以安全重试或取消。"); }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                if (token == previewEpoch) state = state.copy(previewBusy = false, previewError = errorText(e))
            }
        }
    }
    fun cancelPreview() {
        val job = state.preview
        invalidatePreview()
        state = state.copy(message = if (job == null) "已取消；迟到结果不会显示。" else "已取消预览。")
    }
    fun favorite() {
        val proposal = state.selected ?: return
        if (state.savingFavorite || state.favoriteSaved || !valid(proposal.items)) return
        val key = favoriteKey; val conditions = selectedConditions
        state = state.copy(savingFavorite = true)
        scope.launch {
            try { actions.saveOutfit(key, proposal.items, conditions); if (key == favoriteKey) state = state.copy(savingFavorite = false, favoriteSaved = true, message = "已收藏搭配，未计入穿戴。") }
            catch (e: CancellationException) { throw e } catch (e: Exception) { if (key == favoriteKey) state = state.copy(savingFavorite = false, message = errorText(e)) }
        }
    }
    fun wear(date: String, feedback: String, remember: Boolean): Boolean {
        val proposal = state.selected ?: return false
        if (state.recordingWear || state.wearRecorded || !valid(proposal.items)) return false
        if (!validDate(date) || date > today) { state = state.copy(message = "实际穿戴日期应为今天或过去的有效日期。"); return false }
        val key = wearKey
        state = state.copy(recordingWear = true)
        scope.launch {
            try { actions.recordWear(key, proposal.items, date, feedback, remember); if (key == wearKey) state = state.copy(recordingWear = false, wearRecorded = true, message = "已记录实际穿戴。") }
            catch (e: CancellationException) { throw e } catch (e: Exception) { if (key == wearKey) state = state.copy(recordingWear = false, message = errorText(e)) }
        }
        return true
    }
    fun savePreview() {
        val job = state.preview?.takeIf { it.status == JobStatus.SUCCEEDED } ?: return
        if (state.savingPreview || state.deletingPreview || state.previewSavedUri != null) return
        val token = previewEpoch
        state = state.copy(savingPreview = true)
        scope.launch {
            try { val uri = actions.savePreview(job); if (token == previewEpoch) state = state.copy(savingPreview = false, previewSavedUri = uri, message = if (actions.demo) "示意图已标记保存（演示会话）；可导出图片。" else "预览已保存到本地。") }
            catch (e: CancellationException) { throw e } catch (e: Exception) { if (token == previewEpoch) state = state.copy(savingPreview = false, message = errorText(e)) }
        }
    }
    fun deletePreview() {
        val job = state.preview ?: return
        if (state.deletingPreview || state.savingPreview) return
        val savedUri = state.previewSavedUri; val token = previewEpoch
        state = state.copy(deletingPreview = true)
        scope.launch {
            try { actions.deletePreview(job, savedUri); if (token == previewEpoch) { invalidatePreview(); state = state.copy(message = "预览已删除。导出到其他位置的副本请自行删除。") } }
            catch (e: CancellationException) { throw e } catch (e: Exception) { if (token == previewEpoch) state = state.copy(deletingPreview = false, message = errorText(e)) }
        }
    }
    fun notify(message: String) { state = state.copy(message = message) }
    override fun onCleared() { scope.cancel(); super.onCleared() }
}

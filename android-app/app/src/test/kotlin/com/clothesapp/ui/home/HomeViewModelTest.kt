package com.clothesapp.ui.home

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private fun TestScope.model(actions: OutfitActions = DemoOutfitActions()) = HomeViewModel(actions, backgroundScope)
    private suspend fun TestScope.ready(vm: HomeViewModel) { advanceTimeBy(200); runCurrent(); vm.recommend(); advanceTimeBy(700); runCurrent() }
    private suspend fun TestScope.preview(vm: HomeViewModel) { vm.choosePhoto("content://test/person"); vm.startPreview(); advanceTimeBy(3500); runCurrent() }
    @Test fun changedOutfitAndCancelledJobCannotDeliverOldPreview() = runTest {
        val vm = model(); ready(vm)
        vm.choosePhoto("content://test/person"); vm.startPreview(); advanceTimeBy(300); runCurrent()
        val ids = vm.state.selected!!.items.map { it.id }.toSet()
        vm.manual((ids - "trousers") + "jeans")
        advanceTimeBy(4000); runCurrent()
        assertNull(vm.state.preview)
        vm.startPreview(); advanceTimeBy(300); runCurrent(); vm.cancelPreview()
        advanceTimeBy(4000); runCurrent(); assertNull(vm.state.preview); assertFalse(vm.state.previewBusy)
    }
    @Test fun successfulPreviewCanBeSavedAndDeletedWithoutRecordingWear() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm); preview(vm)
        assertEquals(JobStatus.SUCCEEDED, vm.state.preview?.status)
        vm.savePreview(); advanceTimeBy(300); runCurrent(); assertNotNull(vm.state.previewSavedUri)
        vm.deletePreview(); advanceTimeBy(300); runCurrent(); assertNull(vm.state.preview)
        assertTrue(actions.wears.isEmpty())
    }
    @Test fun favoriteAndWearHaveSeparateIdempotentWrites() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm)
        vm.favorite(); vm.favorite(); advanceTimeBy(300); runCurrent()
        assertEquals(1, actions.favorites.size); assertTrue(actions.wears.isEmpty())
        vm.wear(vm.today, "肩部偏紧", false); vm.wear(vm.today, "肩部偏紧", false)
        advanceTimeBy(300); runCurrent(); vm.choosePhoto("content://different")
        vm.wear(vm.today, "重复", false); advanceTimeBy(300); runCurrent()
        assertEquals(1, actions.wears.size); assertEquals("肩部偏紧", actions.wears.values.single().feedback)
    }
    @Test fun saveFailurePreservesDraftAndCanRetry() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm)
        actions.scenario = DemoOutfitActions.Scenario.SAVE_FAILURE
        vm.favorite(); advanceTimeBy(300); runCurrent()
        assertFalse(vm.state.favoriteSaved); assertFalse(vm.state.savingFavorite); assertNotNull(vm.state.selected)
        actions.scenario = DemoOutfitActions.Scenario.NORMAL
        vm.favorite(); advanceTimeBy(300); runCurrent(); assertTrue(vm.state.favoriteSaved)
    }
    @Test fun lockedTopSurvivesReplacementAndLayerChanges() = runTest {
        val vm = model(); ready(vm); vm.toggleLock("shirt")
        vm.recommend("trousers"); advanceTimeBy(700); runCurrent()
        assertTrue(vm.state.selected!!.items.any { it.id == "shirt" })
        assertTrue(vm.state.selected!!.items.any { it.id == "jeans" })
        vm.addLayer("coat"); assertEquals(listOf("TOP", "OUTERWEAR", "BOTTOM", "SHOES"), vm.state.selected!!.items.map { it.slot })
        vm.toggleLock("coat"); vm.removeLayer("coat"); assertTrue(vm.state.selected!!.items.any { it.id == "coat" })
        vm.toggleLock("coat"); vm.removeLayer("coat"); assertFalse(vm.state.selected!!.items.any { it.id == "coat" })
        assertFalse(vm.manual(setOf("dress")))
    }
    @Test fun invalidInputAndFutureWearAreRejected() = runTest {
        val vm = model(); advanceTimeBy(200); runCurrent()
        vm.editConditions(OutfitConditions(date = "2026-02-30")); vm.recommend(); runCurrent(); assertNull(vm.state.selected)
        vm.editConditions(OutfitConditions(temperature = "NaN")); vm.recommend(); runCurrent(); assertNull(vm.state.selected)
        vm.editConditions(OutfitConditions()); ready(vm)
        assertFalse(vm.wear("2999-01-01", "", false))
    }
    @Test fun failedAndPartialPreviewRemainExplicit() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm)
        actions.scenario = DemoOutfitActions.Scenario.PREVIEW_FAILURE
        preview(vm); assertEquals(JobStatus.FAILED, vm.state.preview?.status); assertNotNull(vm.state.previewError)
        actions.scenario = DemoOutfitActions.Scenario.PARTIAL
        vm.startPreview(); advanceTimeBy(3500); runCurrent()
        assertEquals(JobStatus.SUCCEEDED, vm.state.preview?.status)
        assertEquals(1, vm.state.preview!!.garmentIds.size)
    }
    @Test fun transportRetryReusesIdempotencyKey() = runTest {
        val demo = DemoOutfitActions(); val keys = mutableListOf<String>()
        val fake = object : OutfitActions by demo {
            override suspend fun createTryOnJob(request: PreviewRequest): TryOnJob {
                keys.add(request.idempotencyKey)
                if (keys.size == 1) error("断网")
                return demo.createTryOnJob(request)
            }
        }
        val vm = model(fake); ready(vm); preview(vm); assertNotNull(vm.state.previewError)
        vm.startPreview(retryTransport = true); advanceTimeBy(3500); runCurrent()
        assertEquals(2, keys.size); assertEquals(keys[0], keys[1]); assertEquals(JobStatus.SUCCEEDED, vm.state.preview?.status)
    }
    @Test fun changedConditionsIgnoreLateRecommendation() = runTest {
        val demo = DemoOutfitActions()
        val fake = object : OutfitActions by demo {
            override suspend fun recommend(input: OutfitConditions, lockedIds: Set<String>, excludedIds: Set<String>): Recommendation = withContext(NonCancellable) {
                delay(1000); demo.recommend(input, lockedIds, excludedIds)
            }
        }
        val vm = model(fake); advanceTimeBy(200); runCurrent(); vm.recommend(); runCurrent()
        vm.editConditions(OutfitConditions(event = "面试")); advanceTimeBy(2000); runCurrent()
        assertNull(vm.state.selected); assertFalse(vm.state.recommending)
    }
    @Test fun unknownIdsInRecommendationAreRejected() = runTest {
        val demo = DemoOutfitActions()
        val fake = object : OutfitActions by demo {
            override suspend fun recommend(input: OutfitConditions, lockedIds: Set<String>, excludedIds: Set<String>) = Recommendation(listOf(OutfitProposal(listOf(OutfitGarment("fake", "虚构裙子", "DRESS")), "错误")))
        }
        val vm = model(fake); ready(vm); assertNull(vm.state.selected); assertTrue(vm.state.issues.isNotEmpty())
    }
    @Test fun wrongRevisionInPreviewIsNotDisplayed() = runTest {
        val demo = DemoOutfitActions()
        val fake = object : OutfitActions by demo {
            override suspend fun getTryOnJob(id: String): TryOnJob = demo.getTryOnJob(id).copy(revision = 999)
        }
        val vm = model(fake); ready(vm); preview(vm)
        assertNotNull(vm.state.previewError); assertNotEquals(JobStatus.SUCCEEDED, vm.state.preview?.status)
    }
    @Test fun selectingSameOutfitDoesNotDuplicateWearOrDiscardPreview() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm); preview(vm)
        val jobId = vm.state.preview!!.id
        vm.wear(vm.today, "", false); advanceTimeBy(300); runCurrent()
        vm.select(vm.state.selected!!)
        assertTrue(vm.state.wearRecorded); assertEquals(jobId, vm.state.preview!!.id)
        assertFalse(vm.wear(vm.today, "", false)); assertEquals(1, actions.wears.size)
    }
    @Test fun replacingPhotoRejectsPreviousImageWithoutResettingFavorite() = runTest {
        val vm = model(); ready(vm); vm.favorite(); advanceTimeBy(300); runCurrent()
        vm.choosePhoto("content://old"); vm.startPreview(); advanceTimeBy(300); runCurrent()
        vm.choosePhoto("content://new"); advanceTimeBy(4000); runCurrent()
        assertNull(vm.state.preview); assertTrue(vm.state.favoriteSaved)
    }
    @Test fun unavailableWardrobeInvalidatesOldSelection() = runTest {
        val actions = DemoOutfitActions(); val vm = model(actions); ready(vm)
        actions.scenario = DemoOutfitActions.Scenario.EMPTY
        vm.refreshWardrobe(); advanceTimeBy(300); runCurrent()
        assertNull(vm.state.selected)
        vm.recommend(); advanceTimeBy(700); runCurrent()
        assertTrue(vm.state.options.isEmpty()); assertTrue(vm.state.issues.isNotEmpty())
    }
    @Test fun weatherFailureAllowsManualRecommendation() = runTest {
        val vm = model(); advanceTimeBy(200); runCurrent()
        vm.editConditions(OutfitConditions(city = "广州", date = "2026-12-03"))
        vm.weather(); advanceTimeBy(400); runCurrent()
        assertFalse(vm.state.weatherLoading); assertNotNull(vm.state.message)
        vm.editConditions(vm.state.conditions.copy(temperature = "18", weather = "小雨"))
        vm.recommend(); advanceTimeBy(700); runCurrent(); assertNotNull(vm.state.selected)
    }
    @Test fun lateWeatherDoesNotReplaceManualInput() = runTest {
        val demo = DemoOutfitActions()
        val fake = object : OutfitActions by demo {
            override suspend fun getWeather(city: String, date: String): WeatherInfo {
                delay(800); return WeatherInfo(city, date, "5", "雨", "08:00")
            }
        }
        val vm = model(fake); advanceTimeBy(200); runCurrent()
        vm.editConditions(OutfitConditions(city = "广州", date = "2026-12-03"))
        vm.weather(); runCurrent()
        vm.editConditions(vm.state.conditions.copy(temperature = "22", weather = "室内"))
        advanceTimeBy(1000); runCurrent()
        assertEquals("22", vm.state.conditions.temperature); assertNull(vm.state.weatherUpdated)
    }
}

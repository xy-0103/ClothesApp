package com.clothesapp.ui.home

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.clothesapp.R
import com.clothesapp.ui.components.ClothesAppTheme
import com.clothesapp.ui.navigation.ClothesNavigation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeFlowTest {
    @get:Rule val compose = createComposeRule()
    private fun awaitText(text: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun click(text: String) { compose.onNodeWithText(text).performScrollTo().performClick() }
    @Test fun recommendationLockLayerFavoriteAndNavigation() {
        val vm = HomeViewModel()
        compose.setContent { ClothesAppTheme { ClothesNavigation(vm) } }
        compose.waitUntil(10000) { !vm.state.loadingWardrobe }
        click("帮我搭一套"); awaitText("方案 1")
        compose.onAllNodesWithText("查看并调整")[0].performScrollTo().performClick()
        awaitText("这一套，为你准备")
        compose.onAllNodesWithText("锁定")[0].performScrollTo().performClick()
        compose.runOnIdle { assertTrue(vm.state.locked.contains("shirt")) }
        click("＋ 加一层外套")
        compose.onNodeWithText("卡其风衣 · 外层 · 外套").performScrollTo().performClick()
        // Text is separate from Checkbox; select via checkbox semantics.
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.onNodeWithText("应用").performClick()
        compose.runOnIdle { assertTrue(vm.state.selected!!.items.any { it.slot == "OUTERWEAR" }) }
        click("收藏这套搭配"); awaitText("已收藏")
        compose.onNodeWithText("衣橱", useUnmergedTree = true).performClick()
        awaitText("这是联调占位页，不代表已实现。")
        compose.onNodeWithText("搭配", useUnmergedTree = true).performClick()
        awaitText("这一套，为你准备")
        compose.runOnIdle { assertTrue(vm.state.favoriteSaved) }
    }
    @Test fun confirmedPreviewShowsPartialImageAndDeletesWithoutRecordingWear() {
        val demo = DemoOutfitActions()
        val vm = HomeViewModel(demo)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File(context.cacheDir, "frontend-test-person.png")
        runBlocking {
            val bitmap = readHomeImage(context, PreviewImage(resource = R.drawable.demo_try_on, demo = true))
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.setContent { ClothesAppTheme { ClothesNavigation(vm) } }
        compose.waitUntil(10000) { !vm.state.loadingWardrobe }
        click("帮我搭一套"); awaitText("方案 1")
        compose.onAllNodesWithText("查看并调整")[0].performScrollTo().performClick()
        compose.runOnIdle { vm.choosePhoto(android.net.Uri.fromFile(file).toString()) }
        click("生成预览"); awaitText("确认照片用途与预览单品")
        compose.onNodeWithText("确认并运行示例").performClick()
        awaitText("联调示意图 · 非本人试穿成果")
        compose.onNodeWithText("部分预览：仅包含下列单品，不代表整套效果。").performScrollTo().assertIsDisplayed()
        click("保存到应用"); awaitText("已保存")
        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        java.io.File(context.getExternalFilesDir(null), "qa-preview.png").outputStream().use {
            screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        click("删除"); compose.onNodeWithText("删除预览").performClick()
        compose.waitUntil(10000) { vm.state.preview == null }
        compose.runOnIdle { assertTrue(demo.wears.isEmpty()) }
        file.delete()
    }
}

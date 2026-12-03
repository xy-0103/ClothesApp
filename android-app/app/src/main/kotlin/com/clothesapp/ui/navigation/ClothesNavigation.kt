package com.clothesapp.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clothesapp.ui.home.HomeScreen
import com.clothesapp.ui.home.HomeViewModel

/** B supplies both screen lambdas at integration; A does not own their implementation. */
@Composable
fun ClothesNavigation(
    model: HomeViewModel,
    wardrobe: @Composable () -> Unit = { IntegrationPlaceholder("衣橱", "由前端 B 接入衣物管理页面") },
    profile: @Composable () -> Unit = { IntegrationPlaceholder("我的", "由前端 B 接入个人档案、收藏和穿戴历史") },
) {
    val stateHolder = rememberSaveableStateHolder()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(tab) { if (tab == 0) model.refreshWardrobe() }
    BackHandler(enabled = tab != 0) { tab = 0 }
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("搭配", "衣橱", "我的").forEachIndexed { index, label ->
                NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { Text(listOf("搭", "衣", "我")[index]) }, label = { Text(label) })
            }
        }
    }) { padding -> Box(Modifier.padding(padding)) {
        stateHolder.SaveableStateProvider(tab) {
            when (tab) { 0 -> HomeScreen(model, openWardrobe = { tab = 1 }, openProfile = { tab = 2 }); 1 -> wardrobe(); else -> profile() }
        }
    } }
}
@Composable
private fun IntegrationPlaceholder(title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(description)
        Text("这是联调占位页，不代表已实现。")
    }
}

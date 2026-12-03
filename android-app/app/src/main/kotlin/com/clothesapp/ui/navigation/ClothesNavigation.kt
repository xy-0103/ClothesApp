package com.clothesapp.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            listOf("搭配", "衣橱", "我的").forEachIndexed { index, label ->
                NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { TabIcon(index, tab == index) }, label = { Text(label) })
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

@Composable
private fun TabIcon(index: Int, selected: Boolean) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(24.dp)) {
        val w = size.width; val h = size.height; val stroke = Stroke(1.7.dp.toPx())
        when(index) {
            0 -> {
                val path = Path().apply { moveTo(w*.5f,h*.1f); lineTo(w*.85f,h*.3f); lineTo(w*.85f,h*.7f); lineTo(w*.5f,h*.9f); lineTo(w*.15f,h*.7f); lineTo(w*.15f,h*.3f); close() }
                drawPath(path,color,style=stroke)
                drawLine(color,Offset(w*.15f,h*.3f),Offset(w*.5f,h*.5f),stroke.width)
                drawLine(color,Offset(w*.85f,h*.3f),Offset(w*.5f,h*.5f),stroke.width)
                drawLine(color,Offset(w*.5f,h*.5f),Offset(w*.5f,h*.9f),stroke.width)
            }
            1 -> {
                drawRoundRect(color,Offset(w*.15f,h*.12f),androidx.compose.ui.geometry.Size(w*.7f,h*.76f),CornerRadius(3.dp.toPx()),style=stroke)
                drawLine(color,Offset(w*.5f,h*.12f),Offset(w*.5f,h*.88f),stroke.width)
                drawCircle(color,1.dp.toPx(),Offset(w*.4f,h*.5f)); drawCircle(color,1.dp.toPx(),Offset(w*.6f,h*.5f))
            }
            else -> {
                drawCircle(color,w*.17f,Offset(w*.5f,h*.28f),style=stroke)
                drawArc(color,180f,180f,false,Offset(w*.18f,h*.55f),androidx.compose.ui.geometry.Size(w*.64f,h*.6f),style=stroke)
            }
        }
    }
}

package com.clothesapp.ui.home

import android.content.Intent
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(model: HomeViewModel, openWardrobe: () -> Unit = {}, openProfile: () -> Unit = {}) {
    val state = model.state
    var details by rememberSaveable { mutableStateOf(false) }
    var selector by rememberSaveable { mutableStateOf<String?>(null) }
    var retryTransport by rememberSaveable { mutableStateOf(false) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var wearDialog by rememberSaveable { mutableStateOf(false) }
    var deleteDialog by rememberSaveable { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportUri by rememberSaveable { mutableStateOf<String?>(null) }
    var exportResource by rememberSaveable { mutableStateOf<Int?>(null) }
    var exportDemo by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            model.choosePhoto(it.toString())
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val image = if (exportUri != null || exportResource != null) PreviewImage(exportUri, exportResource, exportDemo) else null
        if (uri != null && image != null) scope.launch {
            exporting = true
            try { exportHomeImage(context, image, uri); model.notify("图片已导出到你选择的位置。") }
            catch (e: Exception) { model.notify(e.message ?: "导出失败，可重试。") }
            finally { exporting = false; exportUri = null; exportResource = null }
        } else { exportUri = null; exportResource = null }
    }
    val conditionsScroll = rememberScrollState()
    val detailScroll = rememberScrollState()
    BackHandler(enabled = details) { details = false }
    Column(Modifier.fillMaxSize().verticalScroll(if (details) detailScroll else conditionsScroll).imePadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (details) TextButton(onClick = { details = false }) { Text("‹ 返回") }
            Text(if (details) "搭配详情" else "衣尽其用", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (model.actions.demo) Text("演示版", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = openProfile) { Text("档案") }
        }
        state.message?.let { text -> Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(12.dp)) {
            Text(text, Modifier.weight(1f)); TextButton(onClick = model::dismissMessage) { Text("知道了") }
        } } }
        if (!details) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("TODAY'S OUTFIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("今天，想怎么穿？", style = MaterialTheme.typography.headlineSmall)
                        Text("让衣橱里的喜欢，多穿一次。", style = MaterialTheme.typography.bodySmall)
                    }
                    GarmentArt("TOP", Modifier.size(72.dp))
                }
            }
            ConditionsForm(model)
            Card {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("从我的衣橱挑选", style = MaterialTheme.typography.titleSmall)
                        Text(if (state.locked.isEmpty()) "${state.candidates.size} 件可穿 · 可指定想穿的单品" else "已指定 ${state.locked.size} 件单品", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { selector = "指定" }, enabled = !state.loadingWardrobe) { Text("选择 ›") }
                }
            }
            if (state.loadingWardrobe) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = { model.recommend() }, enabled = !state.recommending && !state.loadingWardrobe, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(if (state.recommending) "正在搭配…" else "帮我搭一套") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { selector = "手动" }, enabled = !state.loadingWardrobe) { Text("手动搭配") }
                TextButton(onClick = openWardrobe) { Text("管理衣橱") }
                TextButton(onClick = model::refreshWardrobe) { Text("刷新") }
            }
            if (state.recommending) { LinearProgressIndicator(Modifier.fillMaxWidth()); TextButton(onClick = model::cancelRecommendation) { Text("取消推荐") } }
            state.issues.forEach { Text(it, color = MaterialTheme.colorScheme.error) }

            state.options.forEachIndexed { index, proposal ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("方案 ${index + 1}", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        proposal.items.take(4).forEach { item ->
                            GarmentThumbnail(item, Modifier.weight(1f).height(90.dp))
                        }
                    }
                    Text(proposal.items.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodySmall)
                    Text(if (model.actions.demo) "用已有单品，组合一套轻松日常。" else proposal.reason, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { model.select(proposal); details = true }) { Text("查看并调整") }
                } }
            }
            if (state.selected != null) TextButton(onClick = { details = true }) { Text("继续当前搭配") }
        } else if (state.selected == null) {
            Text("当前没有有效方案。请返回选择衣物或重新推荐。")
            Button(onClick = { details = false }) { Text("返回首页") }
        } else {
            val selected = state.selected
            Text("这一套，为你准备", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                selected.items.take(4).forEach { item -> GarmentThumbnail(item, Modifier.weight(1f).height(110.dp)) }
            }
            state.selectedFor?.let { Text("${it.event.ifBlank { "日常" }}  ·  ${it.date.ifBlank { "随时出发" }}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(if (model.actions.demo) "清爽配色，轻松出门。你可以锁定喜欢的单品，再试试其他组合。" else selected.reason, style = MaterialTheme.typography.bodyMedium)
            var showTips by rememberSaveable { mutableStateOf(false) }
            if (selected.tips.isNotEmpty() && !model.actions.demo) {
                TextButton(onClick = { showTips = !showTips }) { Text(if (showTips) "收起搭配建议" else "查看搭配建议") }
                if (showTips) selected.tips.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Text("搭配单品", style = MaterialTheme.typography.titleMedium)
            selected.items.forEach { item ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GarmentThumbnail(item, Modifier.size(56.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(slotName(item.slot), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { model.toggleLock(item.id) }) { Text(if (item.id in state.locked) "解除锁定" else "锁定") }
                        TextButton(onClick = { model.recommend(item.id) }, enabled = item.id !in state.locked && !state.recommending) { Text("替换") }
                        if (item.slot in setOf("TOP", "OUTERWEAR", "ACCESSORY")) TextButton(onClick = { model.removeLayer(item.id) }, enabled = item.id !in state.locked) { Text("移除") }
                    }
                } }
            }
            if (state.recommending) { LinearProgressIndicator(Modifier.fillMaxWidth()); TextButton(onClick = model::cancelRecommendation) { Text("取消替换") } }
            state.issues.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
            Row {
                TextButton(onClick = { selector = "外套" }) { Text("＋ 加一层外套") }
                TextButton(onClick = { selector = "手动" }) { Text("手动调整整套") }
            }
            HorizontalDivider()
            Text("本人上身预览", style = MaterialTheme.typography.titleMedium)
            Text("效果仅供参考，尺码与舒适度以实际试穿为准。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.photo?.let { HomeImage(PreviewImage(uri = it), "选择的本人照片", Modifier.fillMaxWidth().height(210.dp)) }
            Row {
                OutlinedButton(onClick = { picker.launch(arrayOf("image/jpeg", "image/png")) }) { Text(if (state.photo == null) "选择正面全身照" else "更换照片") }
                if (state.photo != null) TextButton(onClick = model::removePhoto) { Text("移除照片") }
            }
            if (state.previewBusy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(if (state.preview?.status == JobStatus.QUEUED) "任务排队中…" else "正在生成，请稍候…")
                TextButton(onClick = model::cancelPreview) { Text("取消生成") }
            } else {
                Button(onClick = { retryTransport = state.previewError != null; consent = true }, enabled = state.photo != null && !state.deletingPreview && state.preview?.retryable != false) { Text(if (state.previewError != null) "重试预览" else "生成预览") }
                state.previewError?.let { Text(it, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { model.cancelPreview(); retryTransport = false; consent = true }) { Text("放弃原请求，重新生成") }
                }
            }
            state.preview?.takeIf { it.status == JobStatus.SUCCEEDED }?.let { job ->
                val image = job.image
                val partial = job.garmentIds.toSet() != selected.items.map { it.id }.toSet()
                Text(if (image?.demo == true) "联调示意图 · 非本人试穿成果" else "AI 预览", style = MaterialTheme.typography.titleMedium)
                if (partial) Text("部分预览：仅包含下列单品，不代表整套效果。", color = MaterialTheme.colorScheme.error)
                Text(selected.items.filter { it.id in job.garmentIds }.joinToString { it.name })
                if (image != null) HomeImage(image, "预览结果", Modifier.fillMaxWidth().height(320.dp))
                Row {
                    TextButton(onClick = model::savePreview, enabled = !state.savingPreview && !state.deletingPreview && state.previewSavedUri == null) { Text(if (state.savingPreview) "保存中…" else if (state.previewSavedUri != null) "已保存" else "保存到应用") }
                    TextButton(onClick = { exportUri = image?.uri; exportResource = image?.resource; exportDemo = image?.demo == true; export.launch(if (image?.demo == true) "衣尽其用-联调示意图.png" else "衣尽其用-AI预览.png") }, enabled = image != null && !exporting && !state.deletingPreview) { Text(if (exporting) "导出中…" else "导出图片") }
                    TextButton(onClick = { deleteDialog = true }, enabled = !state.savingPreview && !state.deletingPreview) { Text(if (state.deletingPreview) "删除中…" else "删除") }
                }
            }
            HorizontalDivider()
            Button(onClick = model::favorite, enabled = !state.savingFavorite && !state.favoriteSaved, modifier = Modifier.fillMaxWidth()) { Text(if (state.savingFavorite) "收藏中…" else if (state.favoriteSaved) "已收藏" else "收藏这套搭配") }
            OutlinedButton(onClick = { wearDialog = true }, enabled = !state.recordingWear && !state.wearRecorded, modifier = Modifier.fillMaxWidth()) { Text(if (state.recordingWear) "记录中…" else if (state.wearRecorded) "已记录实际穿戴" else "我实际穿了这套") }
            Text("确认实际穿戴后，才会计入穿衣记录。", style = MaterialTheme.typography.bodySmall)
        }
        if (model.actions is DemoOutfitActions) DemoControls(model)
    }
    selector?.let { kind -> GarmentDialog(model, kind, onClose = { selector = null }, onApplied = { if (kind != "指定") details = true; selector = null }) }
    if (consent) {
        val policy = model.actions.uploadPolicy
        val included = model.previewItems()
        AlertDialog(onDismissRequest = { consent = false }, title = { Text("确认照片用途与预览单品") }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("服务方：${policy.provider}"); Text("用途：${policy.purpose}"); Text("留存：${policy.retention}")
            Text("请确认照片为本人照片，且同意用于本次预览。")
            Text("实际入图：${included.joinToString { it.name }}")
            if (included.size < state.selected?.items.orEmpty().size) Text("本次为部分预览。外套叠穿、鞋子与配饰暂不入图；叠穿预览暂未开放。")
        } }, confirmButton = { TextButton(onClick = { consent = false; model.startPreview(retryTransport = retryTransport) }) { Text(if (model.actions.demo) "确认并运行示例" else "同意上传并生成") } }, dismissButton = { TextButton(onClick = { consent = false }) { Text("暂不上传") } })
    }
    if (wearDialog) WearDialog(model, { wearDialog = false }, { wearDialog = false; selector = "手动" })
    if (deleteDialog) AlertDialog(onDismissRequest = { deleteDialog = false }, title = { Text("删除当前预览？") }, text = { Text("删除任务结果及应用内保存副本，保留搭配与穿戴记录。已导出的文件不受影响。") }, confirmButton = { TextButton(onClick = { deleteDialog = false; model.deletePreview() }) { Text("删除预览") } }, dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text("取消") } })
}

@Composable
private fun ConditionsForm(model: HomeViewModel) {
    val state = model.state; val input = state.conditions
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("今天的安排", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("日常", "通勤", "约会", "运动").forEach { event ->
                    FilterChip(input.event == event, { model.editConditions(input.copy(event = event)) }, label = { Text(event) }, modifier = Modifier.weight(1f))
                }
            }
            OutlinedTextField(input.event, { model.editConditions(input.copy(event = it)) }, label = { Text("场合或具体事件") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) { Text(if (expanded) "收起天气与偏好 −" else "天气与偏好 · 选填 ＋") }
            if (expanded) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("INDOOR" to "室内", "OUTDOOR" to "室外", "MIXED" to "混合").forEach { (value, label) -> FilterChip(input.setting == value, { model.editConditions(input.copy(setting = value)) }, label = { Text(label) }) }
                }
                OutlinedTextField(input.dressCode, { model.editConditions(input.copy(dressCode = it)) }, label = { Text("着装要求") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(input.city, { model.editConditions(input.copy(city = it)) }, label = { Text("城市") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(input.date, { model.editConditions(input.copy(date = it)) }, label = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                TextButton(onClick = model::weather, enabled = !state.weatherLoading) { Text(if (state.weatherLoading) "查询天气中…" else "查询天气") }
                Text(state.weatherUpdated?.let { "更新于 $it" } ?: "天气未知也可以搭配", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(input.temperature, { model.editConditions(input.copy(temperature = it)) }, label = { Text("温度 ℃") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(input.weather, { model.editConditions(input.copy(weather = it)) }, label = { Text("晴 / 雨 / 体感") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(input.requirements, { model.editConditions(input.copy(requirements = it)) }, label = { Text("其他偏好，例如肩部宽松") }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
@Composable
private fun GarmentDialog(model: HomeViewModel, kind: String, onClose: () -> Unit, onApplied: () -> Unit) {
    var ids by remember { mutableStateOf(if (kind == "指定") model.state.locked else model.state.selected?.items.orEmpty().map { it.id }.toSet()) }
    var error by remember { mutableStateOf<String?>(null) }
    val list = model.state.candidates.filter { kind != "外套" || it.slot == "OUTERWEAR" }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (kind == "指定") "指定想穿的单品" else if (kind == "外套") "加一层外套" else "选择实际搭配") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(if (kind == "指定") "指定一件即可开始推荐；再点一次可解除。" else "每个部位最多一件，锁定单品必须保留。")
            if (list.isEmpty()) Text("暂无可选衣物，请到衣橱添加或修改可穿状态。")
            list.forEach { item -> Row {
                Checkbox(item.id in ids, { checked ->
                    ids = if (checked) {
                        val sameSlot = list.filter { it.slot == item.slot }.map { it.id }.toSet()
                        (ids - sameSlot) + item.id
                    } else ids - item.id
                }, enabled = kind == "指定" || item.id !in model.state.locked)
                Text("${item.name} · ${slotName(item.slot)}", Modifier.padding(top = 12.dp))
            } }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(onClick = {
        when (kind) {
            "指定" -> { (model.state.locked union ids).filter { (it in model.state.locked) != (it in ids) }.forEach(model::toggleLock); onApplied() }
            "外套" -> { val id = list.firstOrNull { it.id in ids }?.id; if (id == null) error = "请选择一件外套" else { model.addLayer(id); onApplied() } }
            else -> if (model.manual(ids)) onApplied() else error = model.state.message
        }
    }) { Text("应用") } }, dismissButton = { TextButton(onClick = onClose) { Text("取消") } })
}
@Composable
private fun WearDialog(model: HomeViewModel, onClose: () -> Unit, onEdit: () -> Unit) {
    var date by rememberSaveable { mutableStateOf(model.today) }
    var feedback by rememberSaveable { mutableStateOf("") }
    var rememberFeedback by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onClose, title = { Text("确认实际穿戴") }, text = { Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(model.state.selected?.items.orEmpty().joinToString { it.name })
        TextButton(onClick = onEdit) { Text("实际穿的不一样，修改单品") }
        OutlinedTextField(date, { date = it }, label = { Text("实际日期 YYYY-MM-DD") })
        OutlinedTextField(feedback, { feedback = it }, label = { Text("穿着感受或不合适的原因（选填）") })
        Row { Checkbox(rememberFeedback, { rememberFeedback = it }); Text("将反馈写入长期偏好", Modifier.padding(top = 12.dp)) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    } }, confirmButton = { TextButton(onClick = { if (model.wear(date, feedback, rememberFeedback)) onClose() else error = model.state.message }) { Text("确认记录") } }, dismissButton = { TextButton(onClick = onClose) { Text("取消") } })
}
@Composable
private fun DemoControls(model: HomeViewModel) {
    val demo = model.actions as DemoOutfitActions
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(demo.scenario) }
    HorizontalDivider()
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起联调工具" else "联调工具（仅演示版本）") }
    if (expanded) DemoOutfitActions.Scenario.entries.forEach { scenario ->
        val label = when (scenario) { DemoOutfitActions.Scenario.NORMAL -> "正常"; DemoOutfitActions.Scenario.EMPTY -> "衣物不足"; DemoOutfitActions.Scenario.OFFLINE -> "断网"; DemoOutfitActions.Scenario.CONFLICT -> "约束冲突"; DemoOutfitActions.Scenario.PREVIEW_FAILURE -> "预览失败"; DemoOutfitActions.Scenario.PARTIAL -> "部分预览"; DemoOutfitActions.Scenario.SAVE_FAILURE -> "保存失败" }
        FilterChip(selected == scenario, { selected = scenario; demo.scenario = scenario; model.refreshWardrobe() }, label = { Text(label) })
    }
}
private fun slotName(slot: String) = when (slot) { "TOP" -> "内层 · 上装"; "OUTERWEAR" -> "外层 · 外套"; "BOTTOM" -> "下装"; "DRESS" -> "连衣裙"; "SHOES" -> "鞋履"; "ACCESSORY" -> "配饰"; else -> "其他" }

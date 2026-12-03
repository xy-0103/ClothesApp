package com.clothesapp.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** C should resolve signed URLs into local content/file URIs before returning them. */
suspend fun readHomeImage(context: Context, source: PreviewImage): Bitmap = withContext(Dispatchers.IO) {
    val bitmap = if (source.resource != null) {
        val drawable = requireNotNull(context.getDrawable(source.resource))
        Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888).also { result ->
            drawable.setBounds(0, 0, result.width, result.height); drawable.draw(Canvas(result))
        }
    } else {
        val uri = Uri.parse(requireNotNull(source.uri))
        require(uri.scheme in listOf("content", "file", "android.resource")) { "图片需由业务层下载为本地文件后展示。" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片不可读取，请重新选择。" }
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        requireNotNull(context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }) { "图片无法解码" }
    }
    if (source.demo) {
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        canvas.drawRect(0f, 0f, result.width.toFloat(), 52f, Paint().apply { color = android.graphics.Color.WHITE })
        canvas.drawText("DEMO - NOT AI TRY-ON", 12f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; textSize = 25f })
        result
    } else bitmap
}
@Composable
fun HomeImage(source: PreviewImage, description: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var retry by remember(source) { mutableIntStateOf(0) }
    val loaded by produceState<Result<Bitmap>?>(null, source, retry) { value = null; value = runCatching { readHomeImage(context, source) } }
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
        when {
            loaded == null -> Box(Modifier.padding(24.dp)) { CircularProgressIndicator() }
            loaded!!.isFailure -> Column(Modifier.padding(12.dp)) {
                Text(loaded!!.exceptionOrNull()?.message ?: "图片加载失败")
                TextButton(onClick = { retry++ }) { Text("重新加载") }
            }
            else -> Image(loaded!!.getOrThrow().asImageBitmap(), description, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}
suspend fun exportHomeImage(context: Context, image: PreviewImage, destination: Uri) {
    val bitmap = readHomeImage(context, image)
    withContext(Dispatchers.IO) {
        requireNotNull(context.contentResolver.openOutputStream(destination)).use { output -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "保存图片失败" } }
    }
}

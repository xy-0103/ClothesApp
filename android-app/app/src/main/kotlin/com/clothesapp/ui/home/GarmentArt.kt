package com.clothesapp.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Category illustrations are placeholders, never photographs of the user's garments. */
@Composable
fun GarmentThumbnail(item: OutfitGarment, modifier: Modifier = Modifier) {
    if (item.imageUri != null) HomeImage(PreviewImage(uri = item.imageUri), item.name, modifier.clip(RoundedCornerShape(12.dp)))
    else Box(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        GarmentArt(item.slot, Modifier.fillMaxSize().padding(8.dp))
        Text("示意", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
    }
}

@Composable
fun GarmentArt(slot: String, modifier: Modifier = Modifier) {
    val fill = when(slot) { "BOTTOM" -> Color(0xFF657B88); "OUTERWEAR" -> Color(0xFFC5B79F); "SHOES" -> Color(0xFFC5CEC9); else -> Color(0xFFA7C7BD) }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val points = when(slot) {
            "BOTTOM" -> listOf(.28f to .12f, .72f to .12f, .79f to .88f, .55f to .88f, .50f to .43f, .45f to .88f, .21f to .88f)
            "DRESS" -> listOf(.35f to .12f, .65f to .12f, .61f to .40f, .83f to .88f, .17f to .88f, .39f to .40f)
            "SHOES" -> listOf(.19f to .48f, .40f to .48f, .53f to .64f, .81f to .70f, .85f to .84f, .15f to .84f)
            "ACCESSORY" -> listOf(.3f to .35f, .7f to .35f, .8f to .84f, .2f to .84f)
            else -> listOf(.31f to .15f, .42f to .12f, .50f to .22f, .58f to .12f, .69f to .15f, .91f to .34f, .77f to .51f, .68f to .43f, .68f to .87f, .32f to .87f, .32f to .43f, .23f to .51f, .09f to .34f)
        }
        val outline = Path().apply { points.forEachIndexed { i, p -> if(i == 0) moveTo(p.first*w,p.second*h) else lineTo(p.first*w,p.second*h) }; close() }
        drawPath(outline, fill)
        drawPath(outline, Color(0xFF48675C), style = Stroke(1.2.dp.toPx()))
        if(slot == "TOP" || slot == "OUTERWEAR") drawLine(Color(0xFF78988D), Offset(w*.5f,h*.25f), Offset(w*.5f,h*.84f), 1.dp.toPx())
    }
}

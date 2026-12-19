package de.luma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*

// Display metadata only. Never register previews with Packs, Room or the speech services.
private enum class Preview(val code: String,val german: String,val english: String,val native: String) {
    VI("vi","Vietnamesisch","Vietnamese","Tiếng Việt"),
    PL("pl","Polnisch","Polish","Polski")
}

@Composable
internal fun CoursePreviews() {
    var selected by rememberSaveable { mutableStateOf<Preview?>(null) }
    Label("Weitere Sprachen")
    Preview.entries.forEach { lang ->
        Surface(onClick = { selected = lang },shape = round,color = colors.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Canvas(Modifier.size(51.dp,34.dp).clip(RoundedCornerShape(6.dp))) {
                    if (lang == Preview.PL) {
                        drawRect(Color.White)
                        drawRect(Color(0xFFDC143C),Offset(0f,center.y),Size(size.width,center.y))
                    } else {
                        drawRect(Color(0xFFDA251D))
                        drawPath(Path().apply {
                            repeat(10) { i ->
                                val angle = PI * i / 5 - PI / 2
                                val r = size.height * if (i % 2 == 0) .31f else .12f
                                val x = center.x + cos(angle).toFloat() * r
                                val y = center.y + sin(angle).toFloat() * r
                                if (i == 0) moveTo(x,y) else lineTo(x,y)
                            }
                            close()
                        },Color(0xFFFFF000))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(lang.german,style = type.titleMedium,fontWeight = FontWeight.Bold)
                    Text(lang.native,style = type.bodyMedium)
                    Text("In Planung",color = colors.primary,style = type.labelLarge)
                }
                Text("›",style = type.headlineMedium)
            }
        }
    }
    selected?.let { lang ->
        AlertDialog(onDismissRequest = { selected = null },
            title = { Text(lang.german) },text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${lang.native} · ${lang.english} · ${lang.code}",fontWeight = FontWeight.Bold)
                    Text("Diese Sprache ist bereits für Luma geplant. Der Sprachkurs befindet sich noch nicht in der aktiven Entwicklung.")
                }
            },confirmButton = { TextButton(onClick = { selected = null }) { Text("Verstanden") } })
    }
}

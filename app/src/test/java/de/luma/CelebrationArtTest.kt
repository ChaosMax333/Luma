package de.luma

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import de.luma.ui.*
import de.luma.quest.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35],qualifiers = "w780dp-h820dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CelebrationArtTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun renderEveryRankInTheSameFrame() {
        ui.runOnIdle {
            ui.activity.setContent {
                Column(Modifier.fillMaxSize().background(Navy).padding(18.dp),verticalArrangement = Arrangement.Center) {
                    for (pair in Rank.entries.chunked(2)) Row(Modifier.fillMaxWidth()) {
                        for (rank in pair) Column(Modifier.weight(1f).padding(12.dp)) {
                            Text(rank.title,color = Color.White)
                            CelebrationArt(rank,Show(true,true,false,false,null),
                                Modifier.fillMaxWidth().height(182.dp)) { .54f }
                        }
                    }
                }
            }
        }
        ui.waitForIdle()
        ui.runOnIdle {
            val file = java.io.File("build/reports/screens/celebrations.png")
            file.parentFile?.mkdirs()
            val frame = ui.activity.window.decorView.drawToBitmap()
            file.outputStream().use { frame.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
            assertTrue(file.length() > 10000)
        }
    }
}

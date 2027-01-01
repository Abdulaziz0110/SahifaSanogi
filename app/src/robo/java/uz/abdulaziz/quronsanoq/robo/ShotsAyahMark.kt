package uz.abdulaziz.quronsanoq.robo

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont

/**
 * Oyat raqamlari bezak ichida to'g'ri tartibda chiqishini rasmda tekshirish
 * (shriftning raqam ligaturasi ba'zi Android'larda "253" ni "2" + "35" qilib bo'lardi).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-notnight-xhdpi", application = ShotApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class ShotsAyahMark : Kit() {
    @Test
    fun ayahNumbers() {
        val ctl = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val a = ctl.get()
        val samples = listOf(
            "\u0639\u064E\u0644\u0650\u064A\u0645\u064C\u00A0\u0662\u0665\u0663",
            "\u0661 \u0667 \u0662\u0667 \u0669\u0669 \u0661\u0660\u0660 \u0662\u0668\u0666"
        )
        a.setContent {
            Column(Modifier.fillMaxSize().background(Color.White).padding(16.dp)) {
                for (t in samples) {
                    QuranText(
                        t, TextStyle(fontFamily = QuranFont, fontSize = 30.sp, lineHeight = 56.sp, textDirection = TextDirection.Rtl),
                        Color.Black, Modifier.fillMaxWidth()
                    )
                }
            }
        }
        settle(1200)
        shot(a, "ayah_raqamlari")
        ctl.pause().stop().destroy()
    }
}

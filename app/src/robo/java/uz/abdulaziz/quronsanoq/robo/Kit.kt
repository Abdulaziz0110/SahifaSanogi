package uz.abdulaziz.quronsanoq.robo

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import java.io.File
import org.robolectric.Shadows.shadowOf

/**
 * Ekranlarni telefonsiz (Robolectric) ochib rasmga olish. Matn bo'yicha bosish Compose semantika daraxtidan.
 * Ishlatish: gradle -Probo=1 -Pshots=/papka :app:testDebugUnitTest --tests '*Shots*'
 */
abstract class Kit {
    val dir: File = File(System.getProperty("shots") ?: "/tmp/shots").apply { mkdirs() }
    private var clock = 0L

    init {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
    }

    private fun idle() {
        val t = System.nanoTime()
        val step = if (clock == 0L) 0L else ((t - clock) / 1_000_000).coerceIn(0, 200)
        clock = t
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(step))
    }

    fun settle(ms: Long = 1200) {
        val until = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < until) {
            idle()
            Thread.sleep(5)
        }
        idle()
    }

    fun waitFor(ms: Long = 15_000, what: String, cond: () -> Boolean) {
        val until = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < until) {
            idle()
            if (cond()) return
            Thread.sleep(10)
        }
        throw AssertionError("kutilgan holat bo'lmadi: $what")
    }

    fun insets(a: Activity, keyboard: Boolean = false) {
        val d = a.resources.displayMetrics.density
        val i = androidx.core.view.WindowInsetsCompat.Builder()
            .setInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars(), androidx.core.graphics.Insets.of(0, (28 * d).toInt(), 0, 0))
            .setInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars(), androidx.core.graphics.Insets.of(0, 0, 0, (20 * d).toInt()))
            .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, if (keyboard) (300 * d).toInt() else 0))
            .setVisible(androidx.core.view.WindowInsetsCompat.Type.ime(), keyboard).build()
        i.toWindowInsets()?.let { a.window.decorView.dispatchApplyWindowInsets(it) }
        settle(300)
    }

    var keyboard = false

    fun shot(a: Activity, name: String): File {
        insets(a, keyboard)
        val v = a.window.decorView
        val w = v.resources.displayMetrics.widthPixels
        val h = v.resources.displayMetrics.heightPixels
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        settle(500)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        v.draw(cv)
        // ochiq oynalar (dialog, varaq) ham rasmga tushsin
        for (dlg in org.robolectric.shadows.ShadowDialog.getShownDialogs().filter { it.isShowing }) {
            val dv = dlg.window?.decorView ?: continue
            dv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            dv.layout(0, 0, w, h)
            cv.drawColor(0x66000000)
            dv.draw(cv)
        }
        if (keyboard) cv.drawRect(0f, h - 300 * v.resources.displayMetrics.density, w.toFloat(), h.toFloat(), android.graphics.Paint().apply { color = 0xFFB9BEC6.toInt() })
        val f = File(dir, "$name.png")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
        b.recycle()
        return f
    }

    private fun all(v: View): List<View> = if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)

    private fun roots(a: Activity): List<View> =
        listOf(a.window.decorView) + org.robolectric.shadows.ShadowDialog.getShownDialogs().filter { it.isShowing }.mapNotNull { it.window?.decorView }

    @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.ui.InternalComposeUiApi::class)
    fun nodes(a: Activity): List<SemanticsNode> = roots(a).asReversed().flatMap { r ->
        all(r).filter { it.isShown }.filterIsInstance<RootForTest>().flatMap { rt ->
            rt.measureAndLayoutForTest()
            walk(rt.semanticsOwner.unmergedRootSemanticsNode)
        }
    }

    private fun walk(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap { walk(it) }

    fun textOf(n: SemanticsNode): List<String> =
        n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(n.config.getOrNull(SemanticsProperties.EditableText)?.text) +
            n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    fun texts(a: Activity): List<String> = nodes(a).flatMap { textOf(it) }.filter { it.isNotBlank() }

    fun has(a: Activity, text: String): Boolean = texts(a).any { it == text || it.startsWith(text) }

    /** Matni bor va bosiladigan (o'zi yoki ota-onasi) [nth]-tugunni bosadi. */
    fun click(a: Activity, text: String, long: Boolean = false, wait: Long = 700, nth: Int = 0) {
        val l = nodes(a)
        val exact = l.filter { text in textOf(it) }
        val cands = exact.ifEmpty { l.filter { x -> textOf(x).any { it.startsWith(text) } } }
        if (cands.isEmpty()) throw AssertionError("topilmadi: $text\n" + texts(a).take(60))
        val key = if (long) SemanticsActions.OnLongClick else SemanticsActions.OnClick
        val actions = cands.mapNotNull { n ->
            var x: SemanticsNode? = n
            var found: SemanticsNode? = null
            while (x != null && found == null) {
                if (x.config.getOrNull(key)?.action != null) found = x
                x = x.parent
            }
            found
        }.distinctBy { it.id }
        val target = actions.getOrNull(nth) ?: throw AssertionError("bosilmaydi: $text (${actions.size} ta bosiladigan)")
        target.config.getOrNull(key)?.action?.invoke()
        settle(wait)
    }

    private fun subtreeTexts(n: SemanticsNode): List<String> = textOf(n) + n.children.flatMap { subtreeTexts(it) }

    fun write(a: Activity, label: String, value: String) {
        val fields = nodes(a).filter { it.config.getOrNull(SemanticsActions.SetText) != null }
        val n = fields.firstOrNull { f -> subtreeTexts(f).any { it.contains(label) } } ?: fields.singleOrNull()
            ?: throw AssertionError("maydon yo'q: $label")
        n.config.getOrNull(SemanticsActions.SetText)?.action?.invoke(androidx.compose.ui.text.AnnotatedString(value))
        settle(300)
    }

    /** Ekranning ulushlar bilan berilgan nuqtasiga bosish (masalan, mushaf betining o'rtasi). */
    fun tapAt(a: Activity, fx: Float, fy: Float) {
        val v = a.window.decorView
        val x = v.width * fx
        val y = v.height * fy
        val t = android.os.SystemClock.uptimeMillis()
        val down = android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0)
        val up = android.view.MotionEvent.obtain(t, t + 60, android.view.MotionEvent.ACTION_UP, x, y, 0)
        v.dispatchTouchEvent(down)
        settle(80)
        v.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        settle(700)
    }

    fun scroll(a: Activity, dy: Float) {
        nodes(a).lastOrNull { it.config.getOrNull(SemanticsActions.ScrollBy) != null && it.size.height > 300 }
            ?.config?.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, dy)
        settle(400)
    }

    fun close(c: org.robolectric.android.controller.ActivityController<*>?) {
        org.robolectric.shadows.ShadowDialog.getShownDialogs().filter { it.isShowing }.forEach { it.dismiss() }
        c?.pause()?.stop()?.destroy()
        settle(300)
    }
}

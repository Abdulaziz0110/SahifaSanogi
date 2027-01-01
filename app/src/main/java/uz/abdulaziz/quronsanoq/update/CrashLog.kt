package uz.abdulaziz.quronsanoq.update

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import uz.abdulaziz.quronsanoq.BuildConfig

/**
 * Oxirgi qulash haqida yozuv: "Muammoni nusxalash" tugmasi uchun.
 * Faqat texnik ma'lumot: versiya, Android, qurilma modeli va xato joyi. Shaxsiy ma'lumot yozilmaydi.
 */
object CrashLog {

    private const val FILE = "oxirgi_xato.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val lines = sw.toString().lineSequence().take(40).joinToString("\n")
                File(app.filesDir, FILE).writeText(stamp() + "\n" + lines)
            } catch (e: Exception) {
                // yozib bo'lmasa ham asl xato ishlovchiga uzatiladi
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date())

    fun lastCrash(context: Context): String? {
        val f = File(context.filesDir, FILE)
        return if (f.exists()) f.readText().take(6000) else null
    }

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }

    /** Chatga tashlashga tayyor matn. [noCrash] — xato yozilmagan bo'lsa chiqadigan qator. */
    fun report(context: Context, noCrash: String): String = buildString {
        append("Sahifa Sanog'i ").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.VERSION_CODE).append(")\n")
        append("Android ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n")
        append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
        append('\n')
        append(lastCrash(context) ?: noCrash)
    }
}

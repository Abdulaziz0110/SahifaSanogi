package uz.abdulaziz.quronsanoq.widget

import android.content.Context
import android.content.res.Configuration
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColor
import uz.abdulaziz.quronsanoq.MainActivity
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.DurationFormat

/** Bosh ekran vidjeti: yashil muqova, bugungi daqiqalar, maqsad, seriya va davom etish beti. */
class TodayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? QuronApp
        var minutes = 0L
        var goal = 60
        var streak = 0
        var lastPage = 0
        if (app != null) {
            val container = app.container
            val settings = container.settings.current
            goal = settings.dailyGoalMinutes
            val today = DayMath.today()
            minutes = DurationFormat.minutes(
                container.repository.activeMillisBetween(
                    DayMath.startOfDay(today),
                    DayMath.startOfDay(today.plusDays(1))
                )
            )
            streak = DayMath.streak(container.repository.allSessions(), goal, today).current
            if (settings.hasLastPage) lastPage = settings.lastPage
        }
        val title = context.getString(R.string.widget_title)
        val minutesText = context.getString(R.string.widget_minutes, minutes, goal)
        val streakText = context.getString(R.string.widget_streak, streak) +
            if (lastPage > 0) " · " + context.getString(R.string.widget_continue, lastPage) else ""
        val progress = (minutes.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

        val cover = dayNight(context, R.color.s_cover)
        val coverDeep = dayNight(context, R.color.s_cover_deep)
        val gold = dayNight(context, R.color.s_gold_bright)
        val onCover = dayNight(context, R.color.s_on_cover)
        val onCoverSoft = dayNight(context, R.color.s_on_cover_soft)

        provideContent {
            run {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(cover)
                        .cornerRadius(R.dimen.widget_corner)
                        .padding(R.dimen.widget_padding)
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = TextStyle(color = gold),
                        maxLines = 1
                    )
                    Text(
                        text = minutesText,
                        style = TextStyle(color = onCover, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(R.dimen.widget_gap))
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = GlanceModifier.fillMaxWidth(),
                        color = gold,
                        backgroundColor = coverDeep
                    )
                    Spacer(modifier = GlanceModifier.height(R.dimen.widget_gap))
                    Text(
                        text = streakText,
                        style = TextStyle(color = onCoverSoft),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/**
 * Vidjet rangi: kunduzgi va tungi qiymat colors.xml'dan (ilova bilan bitta manba).
 * ColorProvider(R.color.x) kutubxona ichki API'si bo'lgani uchun ishlatilmaydi.
 */
private fun dayNight(context: Context, res: Int): GlanceColor {
    fun colorIn(night: Boolean): Int {
        val cfg = Configuration(context.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        return context.createConfigurationContext(cfg).getColor(res)
    }
    return ColorProvider(
        day = androidx.compose.ui.graphics.Color(colorIn(false)),
        night = androidx.compose.ui.graphics.Color(colorIn(true))
    )
}

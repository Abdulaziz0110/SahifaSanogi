package uz.abdulaziz.quronsanoq.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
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
import uz.abdulaziz.quronsanoq.MainActivity
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.DurationFormat

/** Bosh ekran vidjeti: bugungi daqiqalar, maqsad va seriya. */
class TodayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? QuronApp
        var minutes = 0L
        var goal = 60
        var streak = 0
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
        }
        val title = context.getString(R.string.widget_title)
        val minutesText = context.getString(R.string.widget_minutes, minutes, goal)
        val streakText = context.getString(R.string.widget_streak, streak)
        val progress = (minutes.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .cornerRadius(R.dimen.widget_corner)
                        .padding(R.dimen.widget_padding)
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
                        maxLines = 1
                    )
                    Text(
                        text = minutesText,
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(R.dimen.widget_gap))
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = GlanceModifier.fillMaxWidth(),
                        color = GlanceTheme.colors.primary,
                        backgroundColor = GlanceTheme.colors.surfaceVariant
                    )
                    Spacer(modifier = GlanceModifier.height(R.dimen.widget_gap))
                    Text(
                        text = streakText,
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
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

package com.alirezaiyan.vokab.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.alirezaiyan.vokab.MainActivity
import domain.widget.model.DailyWidgetData
import kotlinx.coroutines.flow.MutableStateFlow
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.today_day_done
import lexicon.resources.generated.resources.today_words_left
import lexicon.resources.generated.resources.widget_empty
import lexicon.resources.generated.resources.widget_hint
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

// Brand colors from the app's design system (AppColors + AppTheme)
private val Primary = ColorProvider(Color(0xFF6A45E0), Color(0xFFA78BFA))
private val PrimarySoft = ColorProvider(Color(0xFFEFEAFC), Color(0xFF33294F))
private val Streak = ColorProvider(Color(0xFFA85300), Color(0xFFFFB067))
private val StreakSoft = ColorProvider(Color(0xFFFFF0E0), Color(0xFF42301D))
private val OnSurface = ColorProvider(Color(0xFF1E1E1E), Color(0xFFFFFFFE))
private val OnSurfaceVariant = ColorProvider(Color(0xFF6B7280), Color(0xFFCCCCCC))
private val Surface = ColorProvider(Color(0xFFFFFFFF), Color(0xFF201A30))

/** Texts are read before drawing: Glance content can't suspend. A null [streak] hides its chip. */
private class WidgetTexts(val hint: String, val left: String, val streak: String?)

private class WidgetContent(
    val data: DailyWidgetData?,
    val texts: WidgetTexts?,
    val isRevealed: Boolean,
    val empty: String,
)

/**
 * The next word of today's plan as a small flashcard: a tap turns it over, the chips below open the app.
 */
class DailyWordWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = load(context)
        content.value = first
        provideContent {
            val current = content.collectAsState().value ?: first
            GlanceTheme {
                if (current.data != null && current.texts != null) {
                    WordCard(current.data, current.texts, current.isRevealed)
                } else {
                    EmptyCard(current.empty)
                }
            }
        }
    }

    /**
     * Shows what is stored now. Glance doesn't call [provideGlance] again while its session is still alive,
     * so an update alone would keep drawing the old word.
     */
    suspend fun refresh(context: Context) {
        content.value = load(context)
        updateAll(context)
    }

    private suspend fun load(context: Context): WidgetContent {
        val prefs = widgetPrefs(context)
        val data = prefs.readWord()
        val texts = data?.let {
            WidgetTexts(
                hint = getString(Res.string.widget_hint),
                left = if (it.wordsLeft > 0) {
                    getPluralString(Res.plurals.today_words_left, it.wordsLeft, it.wordsLeft)
                } else {
                    getString(Res.string.today_day_done)
                },
                streak = if (it.streakCount > 0) getString(Res.string.completion_streak_days, it.streakCount) else null,
            )
        }
        return WidgetContent(
            data = data,
            texts = texts,
            isRevealed = data != null && prefs.getInt(KEY_REVEALED_ID, -1) == data.wordId,
            empty = getString(Res.string.widget_empty),
        )
    }

    private fun android.content.SharedPreferences.readWord(): DailyWidgetData? {
        return DailyWidgetData(
            wordId = getInt(KEY_WORD_ID, -1),
            word = getString(KEY_WORD, null) ?: return null,
            translation = getString(KEY_TRANSLATION, null) ?: return null,
            streakCount = getInt(KEY_STREAK, 0),
            wordsLeft = getInt(KEY_WORDS_LEFT, 0),
        )
    }

    companion object {
        /** One word for every placed widget, so one value for all of them. */
        private val content = MutableStateFlow<WidgetContent?>(null)

        internal const val KEY_WORD_ID = "displayed_word_id"
        internal const val KEY_WORD = "displayed_word"
        internal const val KEY_TRANSLATION = "displayed_translation"
        internal const val KEY_STREAK = "displayed_streak"
        internal const val KEY_WORDS_LEFT = "displayed_due_count"

        /** The word whose meaning was turned up; another word starts face down again. */
        internal const val KEY_REVEALED_ID = "revealed_word_id"
    }
}

internal fun widgetPrefs(context: Context) = context.getSharedPreferences("lexicon_widget", Context.MODE_PRIVATE)

/** Turns the card over, and back. */
class RevealMeaningAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prefs = widgetPrefs(context)
        val word = prefs.getInt(DailyWordWidget.KEY_WORD_ID, -1)
        val isRevealed = prefs.getInt(DailyWordWidget.KEY_REVEALED_ID, -1) == word
        prefs.edit().putInt(DailyWordWidget.KEY_REVEALED_ID, if (isRevealed) -1 else word).commit()
        DailyWordWidget().refresh(context)
    }
}

@Composable
private fun WordCard(data: DailyWidgetData, texts: WidgetTexts, isRevealed: Boolean) {
    Column(GlanceModifier.fillMaxSize().background(Surface).cornerRadius(24.dp).padding(12.dp)) {
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .cornerRadius(16.dp)
                .clickable(actionRunCallback<RevealMeaningAction>())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = data.word,
                style = TextStyle(
                    color = OnSurface,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = if (isRevealed) data.translation else texts.hint,
                style = TextStyle(
                    color = if (isRevealed) OnSurface else OnSurfaceVariant,
                    fontSize = if (isRevealed) 16.sp else 13.sp,
                    textAlign = TextAlign.Center,
                ),
                maxLines = if (isRevealed) 2 else 1,
            )
        }
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(actionStartActivity<MainActivity>()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chip(texts.left, Primary, PrimarySoft)
            if (texts.streak != null) {
                Spacer(GlanceModifier.width(8.dp))
                Chip(texts.streak, Streak, StreakSoft)
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Surface)
            .cornerRadius(24.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(color = OnSurface, fontSize = 15.sp, textAlign = TextAlign.Center),
        )
    }
}

@Composable
private fun Chip(text: String, textColor: GlanceColorProvider, backgroundColor: GlanceColorProvider) {
    Box(
        modifier = GlanceModifier
            .background(backgroundColor)
            .cornerRadius(16.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

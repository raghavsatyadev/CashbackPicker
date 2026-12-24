package io.github.raghavsatyadev.cashbackpicker.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.FilledButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.raghavsatyadev.cashbackpicker.compose.R
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryAction
import io.github.raghavsatyadev.cashbackpicker.surfaces.EntryIntents
import io.github.raghavsatyadev.cashbackpicker.surfaces.WidgetSummary
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRate
import io.github.raghavsatyadev.cashbackpicker.ui.components.formatRupees
import io.github.raghavsatyadev.cashbackpicker.ui.theme.brandColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Home-screen widget: cashback earned this month and a Scan button (2x1); at 4x2 also the best card
 * for a shop QR plus Photo and Paste. Every button only opens our app.
 */
class CashbackWidget : GlanceAppWidget() {
  override val sizeMode = SizeMode.Responsive(setOf(SMALL, LARGE))

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val first = withContext(Dispatchers.IO) { WidgetData.load(context) }
    provideContent {
      // A session stays open for a while and updateAll only recomposes it, so the numbers have to
      // follow the stores here rather than being read once above.
      val summary by produceState(first) { WidgetData.changes().collect { value = withContext(Dispatchers.IO) { WidgetData.load(context) } } }
      GlanceTheme(colors = colors()) { WidgetContent(summary) }
    }
  }

  /** Wallpaper colours on Android 12+; Charcoal Dust below that. */
  @Composable
  private fun colors() =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme.colors
    else ColorProviders(light = brandColorScheme(dark = false), dark = brandColorScheme(dark = true))

  companion object {
    val SMALL = DpSize(110.dp, 40.dp)
    val LARGE = DpSize(250.dp, 110.dp)
  }
}

class CashbackWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = CashbackWidget()
}

@Composable
private fun WidgetContent(summary: WidgetSummary) {
  val large = LocalSize.current.height >= CashbackWidget.LARGE.height
  Column(
    modifier =
      GlanceModifier.fillMaxSize()
        .appWidgetBackground()
        .background(GlanceTheme.colors.widgetBackground)
        .cornerRadius(24.dp)
        .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (large) LargeContent(summary) else EarnedRow(summary, scanButton = true)
  }
}

@Composable
private fun EarnedRow(summary: WidgetSummary, scanButton: Boolean) {
  val context = LocalContext.current
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(modifier = GlanceModifier.defaultWeight()) {
      Text(
        context.getString(R.string.widget_earned_label),
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
      )
      Text(
        formatRupees(summary.earnedThisMonth),
        maxLines = 1,
        style =
          TextStyle(
            color = if (summary.earnedThisMonth > 0.0) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
          ),
      )
    }
    if (scanButton) {
      CircleIconButton(
        imageProvider = ImageProvider(R.drawable.ic_surface_scan),
        contentDescription = context.getString(R.string.widget_scan),
        onClick = actionStartActivity(EntryIntents.intent(context, EntryAction.SCAN)),
        backgroundColor = GlanceTheme.colors.primary,
        contentColor = GlanceTheme.colors.onPrimary,
      )
    }
  }
}

@Composable
private fun LargeContent(summary: WidgetSummary) {
  val context = LocalContext.current
  EarnedRow(summary, scanButton = false)
  Spacer(GlanceModifier.height(6.dp))
  Text(
    bestLine(context, summary),
    maxLines = 2,
    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
  )
  Spacer(GlanceModifier.height(8.dp))
  Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    FilledButton(
      text = context.getString(R.string.widget_scan),
      icon = ImageProvider(R.drawable.ic_surface_scan),
      onClick = actionStartActivity(EntryIntents.intent(context, EntryAction.SCAN)),
      modifier = GlanceModifier.defaultWeight(),
    )
    Spacer(GlanceModifier.width(8.dp))
    CircleIconButton(
      imageProvider = ImageProvider(R.drawable.ic_surface_photo),
      contentDescription = context.getString(R.string.widget_photo),
      onClick = actionStartActivity(EntryIntents.intent(context, EntryAction.PHOTO)),
      backgroundColor = GlanceTheme.colors.secondaryContainer,
      contentColor = GlanceTheme.colors.onSecondaryContainer,
    )
    Spacer(GlanceModifier.width(8.dp))
    CircleIconButton(
      imageProvider = ImageProvider(R.drawable.ic_surface_paste),
      contentDescription = context.getString(R.string.widget_paste),
      onClick = actionStartActivity(EntryIntents.intent(context, EntryAction.PASTE)),
      backgroundColor = GlanceTheme.colors.tertiaryContainer,
      contentColor = GlanceTheme.colors.onTertiaryContainer,
    )
  }
}

private fun bestLine(context: Context, summary: WidgetSummary): String {
  val best = summary.best ?: return context.getString(R.string.widget_no_cards)
  val rate = formatRate(best.ratePercent) + "%"
  return if (best.appName != null) {
    context.getString(R.string.widget_best_via, best.cardName, rate, best.appName)
  } else {
    context.getString(R.string.widget_best, best.cardName, rate)
  }
}

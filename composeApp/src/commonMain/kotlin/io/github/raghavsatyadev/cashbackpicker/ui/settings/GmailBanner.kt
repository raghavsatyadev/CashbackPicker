package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanSource
import io.github.raghavsatyadev.cashbackpicker.data.db.ScanStatus
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_action
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_banner
import io.github.raghavsatyadev.cashbackpicker.resources.gmail_signin_title
import io.github.raghavsatyadev.cashbackpicker.resources.ic_close_filled
import io.github.raghavsatyadev.cashbackpicker.resources.import_close
import io.github.raghavsatyadev.cashbackpicker.resources.settings_track_gmail_signin_failed
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_action
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_banner
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_locked_title
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_locked_more
import io.github.raghavsatyadev.cashbackpicker.track.GmailSync
import io.github.raghavsatyadev.cashbackpicker.track.LockedStatements
import io.github.raghavsatyadev.cashbackpicker.track.MailClient
import io.github.raghavsatyadev.cashbackpicker.track.ScanCoordinator
import io.github.raghavsatyadev.cashbackpicker.ui.theme.AppMotion
import io.github.raghavsatyadev.cashbackpicker.ui.theme.LocalAnimationsEnabled
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val DISMISSED_KEY = "gmail_signin_banner_dismissed"

/** Signs in and scans; a null [fullScan] finishes a full scan still owed, or just catches up. False when sign-in fails. */
internal suspend fun GmailSync.connectAndScan(scans: ScanCoordinator, fullScan: Boolean? = null): Boolean {
  if (!connect()) return false
  val done = scans.checkpoints.value[ScanSource.GMAIL]?.status == ScanStatus.COMPLETED
  scans.scheduleAutoScan()
  scans.startOrResume(ScanSource.GMAIL, fullScan = fullScan ?: !done)
  return true
}

private enum class BannerKind { SIGN_IN, LOCKED }

/**
 * Column with [content] below a banner shown while Gmail is on but its sign-in has gone (checked each
 * time the app comes to the front), or while card statements found there wait for a password. Once
 * closed it stays away until a sign-in is lost again or a newer locked statement comes in; Settings
 * keeps showing both.
 */
@Composable
fun GmailBannerHost(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  val sync = koinInject<GmailSync>()
  val scans = koinInject<ScanCoordinator>()
  val local = koinInject<Settings>()
  val prefs by koinInject<SettingsStore>().settings.collectAsStateWithLifecycle()
  val checkpoints by scans.checkpoints.collectAsStateWithLifecycle()
  val needed by sync.signInNeeded.collectAsStateWithLifecycle()
  val lockedStatements = koinInject<LockedStatements>()
  val locked by lockedStatements.summary.collectAsStateWithLifecycle()
  var unlocking by rememberSaveable { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  var dismissed by remember { mutableStateOf(local.getBoolean(DISMISSED_KEY, false)) }
  var connecting by remember { mutableStateOf(false) }
  var failed by remember { mutableStateOf(false) }
  var bannerPx by remember { mutableIntStateOf(0) }

  val scanLostSignIn = checkpoints[ScanSource.GMAIL]?.lastError == MailClient.NOT_SIGNED_IN
  LifecycleResumeEffect(prefs.tracking.gmail, scanLostSignIn) {
    val check = scope.launch { sync.checkSignIn() }
    onPauseOrDispose { check.cancel() }
  }
  LaunchedEffect(needed) {
    if (needed == false) {
      local.remove(DISMISSED_KEY)
      dismissed = false
      failed = false
    }
  }

  val kind =
    when {
      !enabled -> null
      sync.usesGoogle && needed == true -> BannerKind.SIGN_IN.takeIf { !dismissed }
      prefs.tracking.gmail && locked.shouldAsk && !unlocking -> BannerKind.LOCKED
      else -> null
    }
  // What the banner said last, for while it folds away.
  var lastKind by remember { mutableStateOf(BannerKind.SIGN_IN) }
  var lastSenders by remember { mutableStateOf(emptyList<String>()) }
  SideEffect {
    if (kind != null) lastKind = kind
    if (locked.items.isNotEmpty()) lastSenders = locked.senders
  }

  val animate = LocalAnimationsEnabled.current
  Column(modifier) {
    Box(Modifier.onSizeChanged { bannerPx = it.height }) {
      androidx.compose.animation.AnimatedVisibility(
        visible = kind != null,
        enter = if (animate) expandVertically(AppMotion.effects<IntSize>()) else EnterTransition.None,
        exit = if (animate) shrinkVertically(AppMotion.effects<IntSize>(fast = true)) else ExitTransition.None,
      ) {
        when (kind ?: lastKind) {
          BannerKind.SIGN_IN ->
            GmailBanner(
              title = stringResource(Res.string.gmail_signin_title),
              body =
                stringResource(
                  if (failed) Res.string.settings_track_gmail_signin_failed else Res.string.gmail_signin_banner
                ),
              action = stringResource(Res.string.gmail_signin_action),
              busy = connecting,
              onAction = {
                connecting = true
                scope.launch {
                  try {
                    failed = !sync.connectAndScan(scans)
                  } finally {
                    connecting = false
                  }
                }
              },
              onDismiss = {
                local.putBoolean(DISMISSED_KEY, true)
                dismissed = true
              },
            )
          BannerKind.LOCKED ->
            GmailBanner(
              title = stringResource(Res.string.stmt_locked_title),
              body = stringResource(Res.string.stmt_locked_banner, bankList(locked.senders.ifEmpty { lastSenders })),
              action = stringResource(Res.string.stmt_locked_action),
              busy = false,
              onAction = { unlocking = true },
              onDismiss = lockedStatements::dismiss,
            )
        }
      }
    }
    // The banner already clears the status bar, so screens below must not pad for it again.
    val covered = with(LocalDensity.current) { bannerPx.toDp() }
    Column(Modifier.weight(1f).consumeWindowInsets(PaddingValues(top = covered)), content = content)
  }
  if (enabled && unlocking) StatementUnlockPrompt(onClose = { unlocking = false })
}

/** "HDFC Bank, SBI Card +2 more". */
@Composable
private fun bankList(names: List<String>): String {
  val first = names.take(2).joinToString(", ")
  return if (names.size <= 2) first else stringResource(Res.string.stmt_pw_locked_more, first, (names.size - 2).toString())
}

@Composable
private fun GmailBanner(
  title: String,
  body: String,
  action: String,
  busy: Boolean,
  onAction: () -> Unit,
  onDismiss: () -> Unit,
) {
  GlassPanel(
    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    hue = EnergyHue.Coral,
    glow = { 0.72f },
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
        Text(body, style = MaterialTheme.typography.bodySmall)
      }
      EnergyGhostButton(onClick = onAction, enabled = !busy) { Text(action) }
      EnergyIconButton(onClick = onDismiss) {
        Icon(painterResource(Res.drawable.ic_close_filled), stringResource(Res.string.import_close))
      }
    }
  }
}

@Preview
@Composable
private fun GmailBannerLightPreview() {
  PreviewHost(dark = false) {
    GmailBanner(
      title = stringResource(Res.string.gmail_signin_title),
      body = stringResource(Res.string.gmail_signin_banner),
      action = stringResource(Res.string.gmail_signin_action),
      busy = false,
      onAction = {},
      onDismiss = {},
    )
  }
}

@Preview
@Composable
private fun GmailBannerLockedDarkPreview() {
  PreviewHost(dark = true) {
    GmailBanner(
      title = stringResource(Res.string.stmt_locked_title),
      body = stringResource(Res.string.stmt_locked_banner, bankList(listOf("HDFC Bank", "SBI Card", "Axis Bank"))),
      action = stringResource(Res.string.stmt_locked_action),
      busy = false,
      onAction = {},
      onDismiss = {},
    )
  }
}

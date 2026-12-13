@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.platform.LocalPlatformBridge
import io.github.raghavsatyadev.cashbackpicker.platform.LocalTrackingAccess
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_continue
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_done_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_done_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_page
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ranked_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_ranked_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_redirect_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_redirect_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_scan_body
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_scan_title
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_skip
import io.github.raghavsatyadev.cashbackpicker.resources.onboard_start
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSync
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncStatus
import io.github.raghavsatyadev.cashbackpicker.data.CatalogSyncTrigger
import io.github.raghavsatyadev.cashbackpicker.ui.components.CatalogSyncEmptyContent
import io.github.raghavsatyadev.cashbackpicker.ui.components.LottieFiles
import io.github.raghavsatyadev.cashbackpicker.ui.components.ThemedLottie
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewFixtures
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * First-run setup: three intro scenes, then cards and apps, then done. Skippable at every step;
 * skipping or finishing both mark setup done, and Settings can run it again.
 */
@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, onDone: () -> Unit) {
  val bridge = LocalPlatformBridge.current
  val access = LocalTrackingAccess.current
  val catalogSync = koinInject<CatalogSync>()
  val syncTrigger = koinInject<CatalogSyncTrigger>()
  val syncStatus by catalogSync.status.collectAsStateWithLifecycle()
  // Decided once per visit so the pager doesn't shift when the user allows it mid-setup.
  val showRestricted = remember(access) { access.restrictedLikely() }
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(Unit) { viewModel.onEvent(OnboardingEvent.InstalledApps(bridge.installedUpiApps())) }
  OnboardingContent(
    state,
    viewModel::onEvent,
    onSource = bridge::openUrl,
    showRestricted = showRestricted,
    syncStatus = syncStatus,
    onRetrySync = syncTrigger::triggerSyncNow,
    onDone = {
      viewModel.onEvent(OnboardingEvent.Finish)
      onDone()
    },
  )
}

@Composable
fun OnboardingContent(
  state: OnboardingState,
  onEvent: (OnboardingEvent) -> Unit,
  onSource: (String) -> Unit,
  onDone: () -> Unit,
  showRestricted: Boolean = false,
  initialPage: Int = 0,
  syncStatus: CatalogSyncStatus = CatalogSyncStatus(),
  onRetrySync: () -> Unit = {},
) {
  val pages = remember(showRestricted) { Setup.pages(showRestricted) }
  val pager = rememberPagerState(initialPage = initialPage.coerceIn(0, pages.lastIndex)) { pages.size }
  val scope = rememberCoroutineScope()
  val haptics = rememberAppHaptics()
  val last = pager.currentPage == pages.lastIndex
  Scaffold(
    bottomBar = {
      Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onDone, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.onboard_skip)) }
        Spacer(Modifier.weight(1f))
        PageDots(pager.currentPage, pages.size)
        Spacer(Modifier.weight(1f))
        Button(
          onClick = {
            if (last) {
              haptics.confirm()
              onDone()
            } else {
              haptics.tick()
              scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }
          },
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(if (last) Res.string.onboard_start else Res.string.onboard_continue))
        }
      }
    }
  ) { padding ->
    HorizontalPager(pager, Modifier.fillMaxSize().statusBarsPadding().padding(bottom = padding.calculateBottomPadding())) { i ->
      when (pages[i]) {
        Setup.Page.RANKED ->
          Scene(LottieFiles.ONBOARD_WALLET, Res.string.onboard_ranked_title, Res.string.onboard_ranked_body)
        Setup.Page.SCAN -> Scene(LottieFiles.ONBOARD_SCAN, Res.string.onboard_scan_title, Res.string.onboard_scan_body)
        Setup.Page.REDIRECT ->
          Scene(LottieFiles.ONBOARD_REDIRECT, Res.string.onboard_redirect_title, Res.string.onboard_redirect_body)
        Setup.Page.CARDS ->
          if (state.loaded) SetupCards(state, onEvent, onSource)
          else CatalogSyncEmptyContent(status = syncStatus, onRetry = onRetrySync)
        Setup.Page.APPS ->
          if (state.loaded) SetupApps(state, onEvent, onSource)
          else CatalogSyncEmptyContent(status = syncStatus, onRetry = onRetrySync)
        Setup.Page.RESTRICTED -> RestrictedPage()
        Setup.Page.DONE -> Scene(LottieFiles.CELEBRATE, Res.string.onboard_done_title, Res.string.onboard_done_body)
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingWelcomeLightPreview() {
  PreviewHost(dark = false) {
    OnboardingContent(state = sampleOnboardingState(), onEvent = {}, onSource = {}, onDone = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingWelcomeDarkPreview() {
  PreviewHost(dark = true) {
    OnboardingContent(state = sampleOnboardingState(), onEvent = {}, onSource = {}, onDone = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingCardsStepPreview() {
  PreviewHost(dark = false) {
    OnboardingContent(
      state = sampleOnboardingState(),
      onEvent = {},
      onSource = {},
      onDone = {},
      initialPage = Setup.Page.CARDS.ordinal,
    )
  }
}

fun sampleOnboardingState() =
  OnboardingState(
    loaded = true,
    wallet = PreviewFixtures.wallet,
    issuers = persistentListOf("HDFC Bank", "YES Bank"),
    cards = PreviewFixtures.cards,
    apps = PreviewFixtures.apps,
    installedIds = PreviewFixtures.installedIds,
  )

@Composable
private fun Scene(lottie: String, title: org.jetbrains.compose.resources.StringResource, body: org.jetbrains.compose.resources.StringResource) {
  Column(
    Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
  ) {
    ThemedLottie(lottie, Modifier.size(260.dp))
    Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(
      stringResource(body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun Loading() {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
}

/** Page dots: the current one grows into a cookie shape in the primary colour. */
@Composable
private fun PageDots(current: Int, count: Int) {
  val label = stringResource(Res.string.onboard_page, (current + 1).toString(), count.toString())
  Row(Modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    repeat(count) { i ->
      val on = i == current
      val size by animateDpAsState(if (on) 14.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
      val colour by
        animateColorAsState(
          if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
          MaterialTheme.motionScheme.fastEffectsSpec(),
          label = "dotColour",
        )
      val shape = if (on) MaterialShapes.Cookie9Sided.toShape() else MaterialShapes.Circle.toShape()
      Box(Modifier.size(size).clip(shape).background(colour))
    }
  }
}

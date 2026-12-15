package io.github.raghavsatyadev.cashbackpicker.ui.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.cashbackpicker.data.AppSettings
import io.github.raghavsatyadev.cashbackpicker.data.CatalogRepository
import io.github.raghavsatyadev.cashbackpicker.data.ReminderPrefs
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import io.github.raghavsatyadev.cashbackpicker.data.TrackingPrefs
import io.github.raghavsatyadev.cashbackpicker.data.Wallet
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.platform.InstalledApp
import io.github.raghavsatyadev.cashbackpicker.rules.AppMatcher
import io.github.raghavsatyadev.cashbackpicker.rules.CardProduct
import io.github.raghavsatyadev.cashbackpicker.rules.Catalog
import io.github.raghavsatyadev.cashbackpicker.rules.PayApp
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.WalletEvent
import io.github.raghavsatyadev.cashbackpicker.ui.wallet.apply
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Primary onboarding goals that shape downstream setup steps. */
object OnboardingGoalIds {
  const val GOAL_STEP = "goal"
  const val WALLET_STEP = "wallet_cards"
  const val SETUP_CHECKOUT_STEP = "setup_checkout"
  const val SETUP_CAPS_STEP = "setup_caps"
  const val SETUP_IMPORT_STEP = "setup_import"
  const val DEMO_STEP = "demo"
  const val READY_STEP = "ready"

  const val CHECKOUT_FAST = "checkout_fast"
  const val TRACK_CAPS = "track_caps"
  const val AUTO_IMPORT = "auto_import"
}

@Immutable
data class OnboardingState(
  val loaded: Boolean = false,
  val wallet: Wallet = Wallet(),
  val search: String = "",
  val issuer: String? = null,
  val issuers: ImmutableList<String> = persistentListOf(),
  val cards: ImmutableList<CardProduct> = persistentListOf(),
  val apps: ImmutableList<PayApp> = persistentListOf(),
  val installedIds: ImmutableSet<String> = persistentSetOf(),
  /** For card groups: each group's name and versions. */
  val catalog: Catalog? = null,
  val settings: AppSettings = AppSettings(),
)

sealed interface OnboardingEvent {
  data class InstalledApps(val apps: List<InstalledApp>) : OnboardingEvent

  data class Search(val text: String) : OnboardingEvent

  data class Issuer(val issuer: String?) : OnboardingEvent

  data class Wallet(val event: WalletEvent) : OnboardingEvent

  data class SaveGoal(val goalId: String?) : OnboardingEvent

  data object ConfirmScanExplain : OnboardingEvent

  data class SetReminders(val transform: (ReminderPrefs) -> ReminderPrefs) : OnboardingEvent

  data class SetTracking(val transform: (TrackingPrefs) -> TrackingPrefs) : OnboardingEvent

  data class SetThemeMode(val mode: AppThemeMode) : OnboardingEvent

  /** Skip or finish: either way setup never shows again on its own. */
  data object Finish : OnboardingEvent
}

class OnboardingViewModel(
  catalogs: CatalogRepository,
  private val store: WalletStore,
  private val settingsStore: SettingsStore,
) : ViewModel() {
  private val catalog = MutableStateFlow<Catalog?>(null)
  private val installed = MutableStateFlow<List<InstalledApp>?>(null)
  private val search = MutableStateFlow("")
  private val issuer = MutableStateFlow<String?>(null)

  private val filterFlow = combine(search, issuer, settingsStore.settings) { text, iss, prefs -> Triple(text, iss, prefs) }

  val state: StateFlow<OnboardingState> =
    combine(catalog, store.wallet, installed, filterFlow) { c, w, apps, (text, iss, prefs) ->
        if (c == null) return@combine OnboardingState(wallet = w, settings = prefs)
        val ids = AppMatcher.resolve(c, apps.orEmpty()).keys
        OnboardingState(
          loaded = true,
          wallet = w,
          search = text,
          issuer = iss,
          issuers = Setup.issuers(c.cards).toImmutableList(),
          cards = Setup.filterCards(c.cards, text, iss, w, c.groups).toImmutableList(),
          // Installed apps first so the preselected ones sit at the top.
          apps = c.apps.sortedByDescending { it.id in ids }.toImmutableList(),
          installedIds = ids.toImmutableSet(),
          catalog = c,
          settings = prefs,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingState())

  init {
    viewModelScope.launch { catalogs.catalogs.collect { catalog.value = it } }
    // Preselect once, as soon as both the catalogue and the installed list are known.
    viewModelScope.launch {
      val c = catalog.filterNotNull().first()
      val apps = installed.filterNotNull().first()
      store.addApps(Setup.appsToPreselect(AppMatcher.resolve(c, apps).keys, store.wallet.value))
    }
  }

  fun onEvent(event: OnboardingEvent) {
    when (event) {
      is OnboardingEvent.InstalledApps -> installed.value = event.apps
      is OnboardingEvent.Search -> search.value = event.text
      is OnboardingEvent.Issuer -> issuer.value = event.issuer
      is OnboardingEvent.Wallet -> store.apply(event.event)
      is OnboardingEvent.SaveGoal -> settingsStore.update { it.copy(onboardingGoal = event.goalId) }
      OnboardingEvent.ConfirmScanExplain -> settingsStore.update { it.copy(scanExplained = true) }
      is OnboardingEvent.SetReminders -> settingsStore.setReminders(event.transform)
      is OnboardingEvent.SetTracking -> settingsStore.setTracking(event.transform)
      is OnboardingEvent.SetThemeMode -> settingsStore.update { it.copy(themeMode = event.mode) }
      OnboardingEvent.Finish -> settingsStore.update { it.copy(onboardingDone = true) }
    }
  }
}

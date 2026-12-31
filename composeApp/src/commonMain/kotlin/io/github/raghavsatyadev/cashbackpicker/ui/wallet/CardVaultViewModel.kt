package io.github.raghavsatyadev.cashbackpicker.ui.wallet

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.cashbackpicker.data.CardSecrets
import io.github.raghavsatyadev.cashbackpicker.data.CardVault
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How long card details stay on screen after View. */
internal const val SHOW_SECONDS = 60

@Immutable
data class CardVaultUiState(
  /** Nothing is drawn until the vault has been read, so the panel never flips from empty to saved. */
  val loaded: Boolean = false,
  /** Digits in the saved number, and its last four; null when nothing is saved. */
  val digits: Int = 0,
  val last4: String? = null,
  /** The details while they are shown. */
  val shown: CardSecrets? = null,
  val secondsLeft: Int = 0,
  /** What is being typed, while adding or changing. */
  val draft: CardSecrets? = null,
  val saveFailed: Boolean = false,
) {
  /** Something here must not be captured. */
  val private: Boolean
    get() = shown != null || draft != null
}

/** The saved details of one card. They are in memory only while shown or edited, never in saved state. */
class CardVaultViewModel(private val vault: CardVault) : ViewModel() {
  private val _state = MutableStateFlow(CardVaultUiState())
  val state: StateFlow<CardVaultUiState> = _state.asStateFlow()
  private var ids: List<String> = emptyList()
  private var timer: Job? = null

  /** [cardIds]: every id the card on screen has had, the current one first; empty when it isn't owned. */
  fun bind(cardIds: List<String>) {
    if (cardIds == ids && _state.value.loaded) return
    if (cardIds.none { it in ids }) hide()
    ids = cardIds
    if (cardIds.isEmpty()) {
      _state.value = CardVaultUiState()
      return
    }
    viewModelScope.launch {
      val saved = withContext(Dispatchers.IO) { vault.read(cardIds) }
      if (ids == cardIds) _state.update { it.withSaved(saved) }
    }
  }

  /** Call only after the owner confirmed. */
  fun show() {
    val forCard = ids
    viewModelScope.launch {
      val saved = withContext(Dispatchers.IO) { vault.read(forCard) }
      if (ids != forCard || saved == null) return@launch
      _state.update { it.copy(shown = saved, secondsLeft = SHOW_SECONDS, draft = null) }
      startTimer()
    }
  }

  fun hide() {
    timer?.cancel()
    _state.update { it.copy(shown = null, secondsLeft = 0) }
  }

  /** Starts adding, or changing what is saved. Changing needs the owner's confirmation first. */
  fun edit() {
    val forCard = ids
    viewModelScope.launch {
      val saved = withContext(Dispatchers.IO) { vault.read(forCard) }
      if (ids != forCard) return@launch
      hide()
      _state.update { it.copy(draft = saved ?: CardSecrets(), saveFailed = false) }
    }
  }

  fun type(draft: CardSecrets) = _state.update { if (it.draft == null) it else it.copy(draft = draft, saveFailed = false) }

  fun cancelEdit() = _state.update { it.copy(draft = null, saveFailed = false) }

  fun save() {
    val draft = _state.value.draft ?: return
    if (!draft.numberOk || !draft.expiryOk || !draft.cvvOk) return
    val forCard = ids
    viewModelScope.launch {
      val ok = withContext(Dispatchers.IO) { vault.write(forCard, draft) }
      if (ids != forCard) return@launch
      _state.update { if (ok) it.withSaved(draft).copy(draft = null) else it.copy(saveFailed = true) }
    }
  }

  fun forget() {
    val forCard = ids
    viewModelScope.launch {
      withContext(Dispatchers.IO) { vault.forget(forCard) }
      hide()
      if (ids == forCard) _state.value = CardVaultUiState(loaded = true)
    }
  }

  private fun CardVaultUiState.withSaved(saved: CardSecrets?) =
    copy(loaded = true, digits = saved?.number?.length ?: 0, last4 = saved?.number?.takeLast(4))

  /** Counts down, and also ends at the wall-clock deadline, as [delay] stands still while the phone sleeps. */
  @OptIn(ExperimentalTime::class)
  private fun startTimer() {
    timer?.cancel()
    timer =
      viewModelScope.launch {
        val end = Clock.System.now() + SHOW_SECONDS.seconds
        var left = SHOW_SECONDS
        while (left > 0) {
          delay(1.seconds)
          left = minOf(left - 1, (end - Clock.System.now()).inWholeSeconds.toInt())
          _state.update { it.copy(secondsLeft = left.coerceAtLeast(0)) }
        }
        _state.update { it.copy(shown = null) }
      }
  }

  override fun onCleared() {
    _state.value = CardVaultUiState()
  }
}

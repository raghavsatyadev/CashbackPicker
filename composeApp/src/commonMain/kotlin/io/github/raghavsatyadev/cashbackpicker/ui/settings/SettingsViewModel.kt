package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.lifecycle.ViewModel
import io.github.raghavsatyadev.cashbackpicker.data.AppSettings
import io.github.raghavsatyadev.cashbackpicker.data.SettingsStore
import kotlinx.coroutines.flow.StateFlow

sealed interface SettingsEvent {
  data class Wallpaper(val on: Boolean) : SettingsEvent

  data class Haptics(val on: Boolean) : SettingsEvent
}

class SettingsViewModel(private val store: SettingsStore) : ViewModel() {
  val state: StateFlow<AppSettings> = store.settings

  fun onEvent(event: SettingsEvent) {
    when (event) {
      is SettingsEvent.Wallpaper -> store.update { it.copy(useWallpaperColours = event.on) }
      is SettingsEvent.Haptics -> store.update { it.copy(hapticsOn = event.on) }
    }
  }
}

package io.github.raghavsatyadev.cashbackpicker.data

import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * The India day (`yyyy-MM-dd`), emitted again when it changes, so month totals and caps roll over at
 * midnight while a screen stays open.
 */
@OptIn(ExperimentalTime::class)
fun indiaDays(): Flow<String> =
  flow {
      while (true) {
        emit(IndiaTime.dayKey(Clock.System.now().toEpochMilliseconds()))
        delay(1.minutes)
      }
    }
    .distinctUntilChanged()

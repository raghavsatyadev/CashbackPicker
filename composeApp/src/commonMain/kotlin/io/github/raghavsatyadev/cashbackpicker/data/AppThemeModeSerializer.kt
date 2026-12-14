package io.github.raghavsatyadev.cashbackpicker.data

import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Stores [AppThemeMode] as `"LIGHT"` / `"DARK"`. A legacy `"SYSTEM"` (or anything unknown) reads
 * back as the default instead of failing the whole settings document.
 */
object AppThemeModeSerializer : KSerializer<AppThemeMode> {
  override val descriptor = PrimitiveSerialDescriptor("AppThemeMode", PrimitiveKind.STRING)

  override fun serialize(encoder: Encoder, value: AppThemeMode) =
    encoder.encodeString(value.toStorage())

  override fun deserialize(decoder: Decoder): AppThemeMode =
    AppThemeMode.fromStorage(decoder.decodeString())
}

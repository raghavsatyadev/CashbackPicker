package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_bank_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_card_digits
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_amex
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_axis
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_bob
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_hdfc
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_icici
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_idfc
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_indusind
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_kotak
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_sbi
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_format_yes
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_mail_hint
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_mail_name
import io.github.raghavsatyadev.cashbackpicker.resources.stmt_pw_mail_silent
import io.github.raghavsatyadev.cashbackpicker.ui.theme.PreviewHost
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How [bank] builds its statement password: in the words of its own mail ([mailHint]) when it says, else the usual format. */
@Composable
internal fun PasswordHintText(
  bank: String,
  mailHint: String?,
  modifier: Modifier = Modifier,
  fromMail: Boolean = mailHint != null,
  cardName: String? = null,
  /** Last digits of the card, when they are part of its password. */
  cardDigits: String? = null,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    if (fromMail) {
      Text(
        stringResource(if (mailHint != null) Res.string.stmt_pw_mail_hint else Res.string.stmt_pw_mail_silent),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      mailHint?.let { "“$it”" } ?: stringResource(usualFormat(bank) ?: Res.string.stmt_pw_bank_hint),
      style = MaterialTheme.typography.bodyMedium,
      color = if (mailHint != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (cardName != null) {
      Text(
        stringResource(Res.string.stmt_pw_mail_name, cardName),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    if (cardDigits != null) {
      Text(
        stringResource(Res.string.stmt_pw_card_digits, cardDigits),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

/** What each bank usually asks for. Banks change it, so the mail goes first. */
private fun usualFormat(bank: String): StringResource? {
  val k = bank.lowercase()
  return when {
    "hdfc" in k -> Res.string.stmt_pw_format_hdfc
    "icici" in k -> Res.string.stmt_pw_format_icici
    "sbi" in k -> Res.string.stmt_pw_format_sbi
    "axis" in k -> Res.string.stmt_pw_format_axis
    "idfc" in k -> Res.string.stmt_pw_format_idfc
    "kotak" in k -> Res.string.stmt_pw_format_kotak
    "yes" in k -> Res.string.stmt_pw_format_yes
    "bob" in k || "baroda" in k -> Res.string.stmt_pw_format_bob
    "indusind" in k -> Res.string.stmt_pw_format_indusind
    "amex" in k || "american" in k -> Res.string.stmt_pw_format_amex
    else -> null
  }
}

@Preview
@Composable
private fun PasswordHintFromMailPreview() {
  PreviewHost(dark = false) { PasswordHintText("YES Bank", "The password is your Date of Birth in DDMMYYYY format.") }
}

@Preview
@Composable
private fun PasswordHintUsualDarkPreview() {
  PreviewHost(dark = true) { PasswordHintText("HDFC Bank", null, fromMail = true, cardName = "ASHA RANI PATEL", cardDigits = "2222") }
}

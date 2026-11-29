package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.payees_body
import io.github.raghavsatyadev.cashbackpicker.resources.payees_empty
import io.github.raghavsatyadev.cashbackpicker.resources.payees_forget
import io.github.raghavsatyadev.cashbackpicker.resources.payees_header
import io.github.raghavsatyadev.cashbackpicker.resources.payees_person
import io.github.raghavsatyadev.cashbackpicker.resources.payees_shop
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.cashbackpicker.ui.theme.rememberAppHaptics
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Lists payees the user corrected (shop/person, category) and lets them forget one. */
@Composable
fun PayeeMemorySettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val store = koinInject<WalletStore>()
  val wallet by store.wallet.collectAsStateWithLifecycle()
  val haptics = rememberAppHaptics()
  val vpas = (wallet.payeeOverrides.keys + wallet.categoryOverrides.keys).sorted()
  content {
    item(key = "payees-header") { Header(stringResource(Res.string.payees_header)) }
    item(key = "payees-body") {
      Text(
        stringResource(if (vpas.isEmpty()) Res.string.payees_empty else Res.string.payees_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
      )
    }
    vpas.forEach { vpa ->
      item(key = "payee-$vpa") {
        val kind = wallet.payeeOverrides[vpa]
        val category = wallet.categoryOverrides[vpa]
        val kindText = kind?.let { stringResource(if (it == PayeeKind.PERSON) Res.string.payees_person else Res.string.payees_shop) }
        val categoryText = category?.let { stringResource(it.label()).replaceFirstChar { c -> c.uppercase() } }
        ListItem(
          headlineContent = { Text(vpa) },
          supportingContent = { Text(listOfNotNull(kindText, categoryText).joinToString(" · ")) },
          trailingContent = {
            TextButton(
              onClick = {
                haptics.tick()
                store.setPayeeOverride(vpa, null)
                store.setCategoryOverride(vpa, null)
              }
            ) {
              Text(stringResource(Res.string.payees_forget))
            }
          },
        )
      }
    }
  }
}

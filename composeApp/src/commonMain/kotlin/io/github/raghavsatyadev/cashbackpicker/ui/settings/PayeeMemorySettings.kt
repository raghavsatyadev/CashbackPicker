package io.github.raghavsatyadev.cashbackpicker.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyRow
import io.github.raghavsatyadev.cashbackpicker.data.WalletStore
import io.github.raghavsatyadev.cashbackpicker.merchant.PayeeKind
import io.github.raghavsatyadev.cashbackpicker.resources.Res
import io.github.raghavsatyadev.cashbackpicker.resources.payees_body
import io.github.raghavsatyadev.cashbackpicker.resources.payees_empty
import io.github.raghavsatyadev.cashbackpicker.resources.payees_forget
import io.github.raghavsatyadev.cashbackpicker.resources.payees_header
import io.github.raghavsatyadev.cashbackpicker.resources.payees_person
import io.github.raghavsatyadev.cashbackpicker.resources.payees_shop
import io.github.raghavsatyadev.cashbackpicker.resources.recommend_shop_no_credit
import io.github.raghavsatyadev.cashbackpicker.ui.components.label
import io.github.raghavsatyadev.appkit.components.rememberAppHaptics
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Lists payees the user corrected (shop/person, category) and lets them forget one. */
@Composable
fun PayeeMemorySettings(content: @Composable (LazyListScope.() -> Unit) -> Unit) {
  val store = koinInject<WalletStore>()
  val wallet by store.wallet.collectAsStateWithLifecycle()
  val haptics = rememberAppHaptics()
  val vpas = (wallet.payeeOverrides.keys + wallet.noCreditPayees + wallet.categoryOverrides.keys).sorted()
  content {
    item(key = "cat-payees") {
      SettingsCategoryCard(
        title = stringResource(Res.string.payees_header),
        subtitle = stringResource(if (vpas.isEmpty()) Res.string.payees_empty else Res.string.payees_body),
      ) {
        vpas.forEach { vpa ->
          val kind = wallet.payeeOverrides[vpa]
          val category = wallet.categoryOverrides[vpa]
          val kindText =
            when {
              kind == PayeeKind.PERSON -> stringResource(Res.string.payees_person)
              vpa in wallet.noCreditPayees -> stringResource(Res.string.recommend_shop_no_credit)
              kind != null -> stringResource(Res.string.payees_shop)
              else -> null
            }
          val categoryText = category?.let { stringResource(it.label()).replaceFirstChar { c -> c.uppercase() } }
          EnergyRow(
            title = vpa,
            subtitle = listOfNotNull(kindText, categoryText).joinToString(" · ").takeIf { it.isNotEmpty() },
            trailing = {
              EnergyGhostButton(
                onClick = {
                  haptics.tick()
                  store.setPayeeOverride(vpa, null)
                  store.setCategoryOverride(vpa, null)
                },
                danger = true,
              ) {
                Text(stringResource(Res.string.payees_forget))
              }
            },
          )
        }
      }
    }
  }
}

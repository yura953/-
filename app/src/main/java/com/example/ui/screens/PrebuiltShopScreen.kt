package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HardwareCatalog
import com.example.model.PrebuiltRigSpec
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.CircuitBorder
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MinerUiState
import com.example.viewmodel.formatBtc
import com.example.viewmodel.formatUsd

private enum class PrebuiltFilter(val label: String) {
    ALL("Все (30)"),
    STARTER("Бюджет (1–10)"),
    GAMING("Топ ПК (11–20)"),
    MINING("Фермы (21–30)"),
}

@Composable
fun PrebuiltShopScreen(
    state: MinerUiState,
    onBuyPrebuilt: (PrebuiltRigSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(PrebuiltFilter.ALL) }

    val filtered = remember(filter) {
        when (filter) {
            PrebuiltFilter.ALL -> HardwareCatalog.prebuiltRigs
            PrebuiltFilter.STARTER -> HardwareCatalog.prebuiltRigs.filter { it.number in 1..10 }
            PrebuiltFilter.GAMING -> HardwareCatalog.prebuiltRigs.filter { it.number in 11..20 }
            PrebuiltFilter.MINING -> HardwareCatalog.prebuiltRigs.filter { it.number in 21..30 }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "30 ГОТОВЫХ СБОРОК ПК",
                style = MaterialTheme.typography.headlineSmall,
                color = CryptoGold,
            )
            Text(
                text = "Купленный ПК появляется в «Моих ПК» и майнит при включении на рабочем столе.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PrebuiltFilter.entries) { item ->
                    val selected = item == filter
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) ObsidianBg else TextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) CryptoGold else CarbonSurface)
                            .border(1.dp, if (selected) CryptoGold else CircuitBorder, RoundedCornerShape(10.dp))
                            .clickable { filter = item }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 330.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(filtered, key = { it.id }) { spec ->
                val canAfford = state.usdBalance >= spec.priceUsd
                val ownedCount = state.rigs.count { it.prebuiltId == spec.id }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonSurface, RoundedCornerShape(16.dp))
                        .border(
                            1.dp,
                            if (spec.number >= 21) CryptoGold.copy(alpha = 0.55f) else CircuitBorder,
                            RoundedCornerShape(16.dp),
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Filled.Computer,
                                contentDescription = null,
                                tint = if (spec.number >= 21) CryptoGold else CyberCyan,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "СБОРКА №${spec.number} — ${spec.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                if (ownedCount > 0) {
                                    Text(
                                        text = "Куплено: $ownedCount шт.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan,
                                    )
                                }
                            }
                        }

                        Text(
                            text = formatUsd(spec.priceUsd),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont),
                            color = CryptoGold,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarbonSurfaceElevated, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text("CPU: ${spec.cpuName}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text("GPU: ${spec.gpuName}", style = MaterialTheme.typography.bodySmall, color = CyberCyan)
                        Text("RAM: ${spec.ramName} • ${spec.osName}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "+${formatBtc(spec.btcPerMin)} BTC/мин (${formatUsd(spec.usdPerMin)}/мин)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MatrixGreen,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = TextSecondary, modifier = Modifier.height(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${spec.totalWatts}W / БП ${spec.psuWatts}W • Охлаждение ${spec.coolingCapacityWatts}W",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onBuyPrebuilt(spec) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CryptoGold,
                            contentColor = ObsidianBg,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("buy_prebuilt_${spec.number}"),
                    ) {
                        Icon(Icons.Filled.ShoppingBag, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Купить сборку №${spec.number} (${formatUsd(spec.priceUsd)})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

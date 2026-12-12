package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HardwareCatalog
import com.example.model.HardwarePart
import com.example.model.PartCategory
import com.example.model.RigSimulationEngine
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
import com.example.ui.theme.ThermalRed
import com.example.viewmodel.MinerUiState
import com.example.viewmodel.formatBtc
import com.example.viewmodel.formatUsd

@Composable
fun HardwareShopScreen(
    state: MinerUiState,
    onSelectCategory: (PartCategory) -> Unit,
    onBuyToInventory: (HardwarePart) -> Unit,
    onBuyAndInstall: (HardwarePart, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCustomRig = state.rigInSlot(state.selectedDeskSlot)?.takeIf { !it.isPrebuilt }
        ?: state.rigs.firstOrNull { !it.isPrebuilt }
    val parts = HardwareCatalog.partsForCategory(state.selectedShopCategory)

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, CircuitBorder, RoundedCornerShape(14.dp)),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_shop_banner),
                contentDescription = "Магазин комплектующих",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(ObsidianBg.copy(alpha = 0.9f), ObsidianBg.copy(alpha = 0.35f))
                        )
                    )
                    .padding(14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column {
                    Text(
                        text = "МАГАЗИН КОМПЛЕКТУЮЩИХ",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyberCyan,
                    )
                    Text(
                        text = state.selectedShopCategory.roleDescriptionRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(PartCategory.entries) { category ->
                val selected = category == state.selectedShopCategory
                Text(
                    text = category.shortTitleRu,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) ObsidianBg else TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) CyberCyan else CarbonSurface)
                        .border(1.dp, if (selected) CyberCyan else CircuitBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectCategory(category) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("shop_cat_${category.name.lowercase()}"),
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 330.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(parts, key = { it.id }) { part ->
                val ownedCount = state.inventory[part.id] ?: 0
                val canAfford = state.usdBalance >= part.priceUsd
                val compat = activeCustomRig?.let { RigSimulationEngine.canInstallPart(it, part) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonSurface, RoundedCornerShape(14.dp))
                        .border(1.dp, CircuitBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = part.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${part.year} г. • ${part.specLine}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = part.secondarySpecLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatUsd(part.priceUsd),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont),
                                color = CryptoGold,
                            )
                            if (ownedCount > 0) {
                                Text(
                                    text = "На складе: $ownedCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                )
                            }
                        }
                    }

                    if (part.btcPerMin > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CarbonSurfaceElevated, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "+${formatBtc(part.btcPerMin)} BTC/мин",
                                style = MaterialTheme.typography.labelMedium,
                                color = MatrixGreen,
                            )
                            Text(
                                text = "+${formatUsd(part.usdPerMin)}/мин",
                                style = MaterialTheme.typography.labelMedium,
                                color = MatrixGreen,
                            )
                        }
                    } else {
                        Text(
                            text = "Доход не начисляется • Влияние: ${part.category.roleDescriptionRu}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onBuyToInventory(part) },
                            enabled = canAfford,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("buy_part_${part.id}"),
                        ) {
                            Icon(Icons.Filled.ShoppingCart, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("На склад")
                        }

                        if (activeCustomRig != null) {
                            val canInstall = compat?.canInstall == true
                            Button(
                                onClick = { onBuyAndInstall(part, activeCustomRig.uid) },
                                enabled = canAfford && canInstall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyberCyan,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(48.dp)
                                    .testTag("buy_install_${part.id}"),
                            ) {
                                Icon(Icons.Filled.Build, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Поставить",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    if (activeCustomRig != null && compat != null && !compat.canInstall && compat.reason != null) {
                        Text(
                            text = compat.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = ThermalRed,
                        )
                    }
                }
            }
        }
    }
}

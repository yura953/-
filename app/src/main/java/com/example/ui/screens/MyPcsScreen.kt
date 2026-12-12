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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HardwareCatalog
import com.example.model.RigSimulationEngine
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.CircuitBorder
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThermalRed
import com.example.viewmodel.MinerUiState
import com.example.viewmodel.formatBtc
import com.example.viewmodel.formatUsd

@Composable
fun MyPcsScreen(
    state: MinerUiState,
    onCreateCustomRig: () -> Unit,
    onAssignToSlot: (String, Int) -> Unit,
    onUnassignFromSlot: (String) -> Unit,
    onSellSparePart: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = My PCs, 1 = Spare Parts

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SubTabChip(
                text = "Мои компьютеры (${state.rigs.size})",
                selected = subTab == 0,
                onClick = { subTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("subtab_my_pcs"),
            )
            val totalSpares = state.inventory.values.sum()
            SubTabChip(
                text = "Склад деталей ($totalSpares)",
                selected = subTab == 1,
                onClick = { subTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("subtab_spare_parts"),
            )
        }

        if (subTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedButton(
                        onClick = onCreateCustomRig,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("create_custom_rig_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = CyberCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Создать пустой кастомный ПК для сборки", color = CyberCyan)
                    }
                }

                items(state.rigs, key = { it.uid }) { rig ->
                    val diag = state.diagnosticsByRigId[rig.uid] ?: RigSimulationEngine.analyzeRig(rig)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarbonSurface, RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                if (rig.deskSlotIndex != null) CyberCyan.copy(alpha = 0.6f) else CircuitBorder,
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
                                    Icons.Filled.Computer,
                                    contentDescription = null,
                                    tint = if (rig.isPrebuilt) CryptoGold else CyberCyan,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = rig.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = if (rig.deskSlotIndex != null) {
                                            "На столе: Слот #${rig.deskSlotIndex + 1} • ${if (rig.isPoweredOn) "Майнит" else "Выключен"}"
                                        } else {
                                            "В хранилище (не майнит)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rig.isPoweredOn) MatrixGreen else TextSecondary,
                                    )
                                }
                            }
                            Text(
                                text = "${formatUsd(diag.usdPerMin)}/м",
                                style = MaterialTheme.typography.titleSmall,
                                color = MatrixGreen,
                            )
                        }

                        Text(
                            text = "${formatBtc(diag.btcPerMin)} BTC/мин • ${diag.totalWatts}W / ${diag.psuCapacityWatts}W • ${rig.currentTempC.toInt()}°C",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )

                        if (!diag.isCompatible) {
                            Text(
                                text = "Требует доработки: ${diag.compatibilityErrors.firstOrNull() ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ThermalRed,
                            )
                        }

                        // Slot assignment buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (slot in 0..3) {
                                val unlocked = state.isSlotUnlocked(slot)
                                val isHere = rig.deskSlotIndex == slot
                                Button(
                                    onClick = {
                                        if (isHere) onUnassignFromSlot(rig.uid)
                                        else onAssignToSlot(rig.uid, slot)
                                    },
                                    enabled = unlocked,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isHere) MatrixGreen else CarbonSurfaceElevated,
                                        contentColor = if (isHere) ObsidianBg else TextPrimary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp),
                                ) {
                                    Text(
                                        text = if (!unlocked) "🔒#${slot + 1}" else if (isHere) "Слот #${slot + 1} ✓" else "В #${slot + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val inventoryList = state.inventory.entries
                .filter { it.value > 0 }
                .mapNotNull { entry -> HardwareCatalog.findPart(entry.key)?.let { it to entry.value } }

            if (inventoryList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Склад деталей пуст",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Снятые с ПК комплектующие или покупки на склад появятся здесь.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(inventoryList, key = { it.first.id }) { (part, qty) ->
                        val sellValue = part.priceUsd * 0.5
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CarbonSurface, RoundedCornerShape(14.dp))
                                .border(1.dp, CircuitBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${part.name} (x$qty)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "${part.category.shortTitleRu} • ${part.specLine}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onSellSparePart(part.id) },
                                modifier = Modifier.height(42.dp),
                            ) {
                                Icon(Icons.Filled.Sell, contentDescription = "Продать", tint = CryptoGold)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+${formatUsd(sellValue)}", color = CryptoGold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubTabChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (selected) ObsidianBg else TextPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CyberCyan else CarbonSurface)
            .border(1.dp, if (selected) CyberCyan else CircuitBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        maxLines = 1,
    )
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.HardwareCatalog
import com.example.model.HardwarePart
import com.example.model.OwnedPcRig
import com.example.model.PartCategory
import com.example.model.RigSimulationEngine
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.CircuitBorder
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThermalRed
import com.example.viewmodel.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartSlotSheet(
    rig: OwnedPcRig,
    category: PartCategory,
    inventory: Map<String, Int>,
    usdBalance: Double,
    onDismiss: () -> Unit,
    onRemovePart: (PartCategory, Int) -> Unit,
    onInstallFromInventory: (String, Int?) -> Unit,
    onBuyAndInstall: (HardwarePart) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allInCategory = HardwareCatalog.partsForCategory(category)
    val ownedInCategory = allInCategory.filter { (inventory[it.id] ?: 0) > 0 }
    val diagnostics = RigSimulationEngine.analyzeRig(rig)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = category.titleRu,
                style = MaterialTheme.typography.headlineSmall,
                color = CyberCyan,
            )
            Text(
                text = category.roleDescriptionRu,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            // Currently installed section
            if (category == PartCategory.GPU) {
                Text(
                    text = "Установлено видеокарт: ${rig.gpuPartIds.size} / ${diagnostics.maxGpuSlots}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                if (rig.gpuPartIds.isEmpty()) {
                    Text(
                        text = "Видеокарты не установлены",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                } else {
                    rig.gpuPartIds.forEachIndexed { idx, gpuId ->
                        val gpu = HardwareCatalog.findPart(gpuId)
                        if (gpu != null) {
                            InstalledPartRow(
                                name = "#${idx + 1} ${gpu.name}",
                                spec = "${gpu.specLine} • +${formatUsd(gpu.usdPerMin)}/мин • ${gpu.tdpWatts}W",
                                onRemove = { onRemovePart(PartCategory.GPU, idx) },
                            )
                        }
                    }
                }
            } else {
                val installedId = when (category) {
                    PartCategory.CPU -> rig.cpuPartId
                    PartCategory.RAM -> rig.ramPartId
                    PartCategory.MOTHERBOARD -> rig.motherboardPartId
                    PartCategory.PSU -> rig.psuPartId
                    PartCategory.STORAGE -> rig.storagePartId
                    PartCategory.COOLER -> rig.coolerPartId
                    PartCategory.CASE -> rig.casePartId
                    PartCategory.THERMAL_PASTE -> rig.pastePartId
                    PartCategory.GPU -> null
                }
                val installed = HardwareCatalog.findPart(installedId)
                Text(
                    text = "Сейчас установлено:",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                if (installed == null) {
                    Text(
                        text = "Слот пуст — установите деталь со склада или купите ниже",
                        style = MaterialTheme.typography.bodySmall,
                        color = ThermalRed,
                    )
                } else {
                    InstalledPartRow(
                        name = installed.name,
                        spec = "${installed.specLine} • ${installed.secondarySpecLine}",
                        onRemove = { onRemovePart(category, 0) },
                    )
                }
            }

            HorizontalDivider(color = CircuitBorder)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ownedInCategory.isNotEmpty()) {
                    item {
                        Text(
                            text = "НА СКЛАДЕ (готово к установке)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MatrixGreen,
                        )
                    }
                    items(ownedInCategory, key = { "inv_${it.id}" }) { part ->
                        val qty = inventory[part.id] ?: 0
                        val compat = RigSimulationEngine.canInstallPart(
                            rig,
                            part,
                            replaceGpuIndex = if (category == PartCategory.GPU && rig.gpuPartIds.size >= diagnostics.maxGpuSlots) 0 else null,
                        )
                        PartActionRow(
                            part = part,
                            badge = "На складе: $qty",
                            compatible = compat.canInstall,
                            incompatibleReason = compat.reason,
                            buttonText = if (category == PartCategory.GPU && rig.gpuPartIds.size >= diagnostics.maxGpuSlots) "Заменить #1" else "Поставить",
                            buttonEnabled = compat.canInstall,
                            onAction = {
                                val replaceIdx = if (category == PartCategory.GPU && rig.gpuPartIds.size >= diagnostics.maxGpuSlots) 0 else null
                                onInstallFromInventory(part.id, replaceIdx)
                            },
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "МАГАЗИН (купить и сразу поставить)",
                        style = MaterialTheme.typography.labelMedium,
                        color = CryptoGold,
                    )
                }

                items(allInCategory, key = { "shop_${it.id}" }) { part ->
                    val compat = RigSimulationEngine.canInstallPart(rig, part)
                    val canAfford = usdBalance >= part.priceUsd
                    PartActionRow(
                        part = part,
                        badge = formatUsd(part.priceUsd),
                        compatible = compat.canInstall,
                        incompatibleReason = compat.reason,
                        buttonText = "Купить",
                        buttonEnabled = compat.canInstall && canAfford,
                        isBuyButton = true,
                        onAction = { onBuyAndInstall(part) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledPartRow(
    name: String,
    spec: String,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CarbonSurfaceElevated, RoundedCornerShape(12.dp))
            .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = spec, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(onClick = onRemove) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Снять деталь", tint = ThermalRed)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Снять", color = ThermalRed)
        }
    }
}

@Composable
private fun PartActionRow(
    part: HardwarePart,
    badge: String,
    compatible: Boolean,
    incompatibleReason: String?,
    buttonText: String,
    buttonEnabled: Boolean,
    isBuyButton: Boolean = false,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CarbonSurfaceElevated, RoundedCornerShape(12.dp))
            .border(
                1.dp,
                if (compatible) CircuitBorder else ThermalRed.copy(alpha = 0.5f),
                RoundedCornerShape(12.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${part.name} (${part.year})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = "${part.specLine} • ${part.secondarySpecLine}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                if (part.btcPerMin > 0) {
                    Text(
                        text = "+${formatUsd(part.usdPerMin)}/мин",
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixGreen,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onAction,
                enabled = buttonEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBuyButton) CryptoGold else CyberCyan,
                    contentColor = CarbonSurface,
                ),
            ) {
                Icon(
                    imageVector = if (isBuyButton) Icons.Filled.ShoppingCart else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.height(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("$buttonText $badge", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (!compatible && incompatibleReason != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = ThermalRed,
                    modifier = Modifier.height(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = incompatibleReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = ThermalRed,
                )
            }
        } else if (compatible) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MatrixGreen,
                    modifier = Modifier.height(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Совместимо со сборкой",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixGreen,
                )
            }
        }
    }
}

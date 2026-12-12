package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HardwareCatalog
import com.example.model.HardwarePart
import com.example.model.OwnedPcRig
import com.example.model.PartCategory
import com.example.model.RigDiagnostics
import com.example.model.RigSimulationEngine
import com.example.model.ShutdownReason
import com.example.ui.components.PartSlotSheet
import com.example.ui.components.PcTower2DCanvas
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
import com.example.ui.theme.ThermalOrange
import com.example.ui.theme.ThermalRed
import com.example.ui.theme.ThermalRedContainer
import com.example.viewmodel.AppTab
import com.example.viewmodel.MinerUiState
import com.example.viewmodel.formatBtc
import com.example.viewmodel.formatUsd

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MiningDeskScreen(
    state: MinerUiState,
    onSelectSlot: (Int) -> Unit,
    onUnlockSlot: (Int) -> Unit,
    onTogglePower: (String) -> Unit,
    onManualTapBoost: () -> Unit,
    onRemovePart: (String, PartCategory, Int) -> Unit,
    onInstallFromInventory: (String, String, Int?) -> Unit,
    onBuyAndInstall: (HardwarePart, String) -> Unit,
    onNavigateToTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inspectingCategory by remember { mutableStateOf<PartCategory?>(null) }

    val slotIndex = state.selectedDeskSlot
    val slotUnlocked = state.isSlotUnlocked(slotIndex)
    val selectedRig = state.rigInSlot(slotIndex)
    val diagnostics = selectedRig?.let {
        state.diagnosticsByRigId[it.uid] ?: RigSimulationEngine.analyzeRig(it)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 700.dp

        if (isWideLandscape && slotUnlocked && selectedRig != null && diagnostics != null) {
            // 1080p Wide Fullscreen Split View: Left = 2D PC Rig + Boost, Right = Slots + Telemetry + Components
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PcTower2DCanvas(
                        rig = selectedRig,
                        diagnostics = diagnostics,
                        boostActive = state.boostRemainingSec > 0f,
                        onTapCategory = { cat ->
                            if (!selectedRig.isPrebuilt) inspectingCategory = cat
                        },
                        canvasHeight = (this@BoxWithConstraints.maxHeight - 86.dp).coerceIn(240.dp, 480.dp),
                    )
                    ManualBoostButton(
                        enabled = selectedRig.isPoweredOn,
                        boostRemainingSec = state.boostRemainingSec,
                        onClick = onManualTapBoost,
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        DeskSlotsRow(state = state, selectedSlot = slotIndex, onSelectSlot = onSelectSlot)
                    }
                    item {
                        RigTelemetryCard(
                            rig = selectedRig,
                            diagnostics = diagnostics,
                            boostActive = state.boostRemainingSec > 0f,
                            onTogglePower = { onTogglePower(selectedRig.uid) },
                        )
                    }
                    if (selectedRig.shutdownReason != ShutdownReason.NONE ||
                        diagnostics.compatibilityErrors.isNotEmpty() ||
                        diagnostics.warnings.isNotEmpty()
                    ) {
                        item {
                            RigAlertBanner(rig = selectedRig, diagnostics = diagnostics)
                        }
                    }
                    item {
                        ComponentsGridOrSummary(
                            selectedRig = selectedRig,
                            onInspectCategory = { inspectingCategory = it },
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    DeskSlotsRow(state = state, selectedSlot = slotIndex, onSelectSlot = onSelectSlot)
                }

                if (!slotUnlocked) {
                    item {
                        LockedSlotCard(
                            slotIndex = slotIndex,
                            usdBalance = state.usdBalance,
                            onUnlockSlot = onUnlockSlot,
                        )
                    }
                } else if (selectedRig == null) {
                    item {
                        EmptySlotCard(
                            slotIndex = slotIndex,
                            onNavigateToTab = onNavigateToTab,
                        )
                    }
                } else if (diagnostics != null) {
                    item {
                        RigTelemetryCard(
                            rig = selectedRig,
                            diagnostics = diagnostics,
                            boostActive = state.boostRemainingSec > 0f,
                            onTogglePower = { onTogglePower(selectedRig.uid) },
                        )
                    }

                    if (selectedRig.shutdownReason != ShutdownReason.NONE ||
                        diagnostics.compatibilityErrors.isNotEmpty() ||
                        diagnostics.warnings.isNotEmpty()
                    ) {
                        item {
                            RigAlertBanner(rig = selectedRig, diagnostics = diagnostics)
                        }
                    }

                    item {
                        PcTower2DCanvas(
                            rig = selectedRig,
                            diagnostics = diagnostics,
                            boostActive = state.boostRemainingSec > 0f,
                            onTapCategory = { cat ->
                                if (!selectedRig.isPrebuilt) inspectingCategory = cat
                            },
                            canvasHeight = 320.dp,
                        )
                    }

                    item {
                        ManualBoostButton(
                            enabled = selectedRig.isPoweredOn,
                            boostRemainingSec = state.boostRemainingSec,
                            onClick = onManualTapBoost,
                        )
                    }

                    item {
                        ComponentsGridOrSummary(
                            selectedRig = selectedRig,
                            onInspectCategory = { inspectingCategory = it },
                        )
                    }
                }
            }
        }
    }

    val openCategory = inspectingCategory
    if (openCategory != null && selectedRig != null && !selectedRig.isPrebuilt) {
        PartSlotSheet(
            rig = selectedRig,
            category = openCategory,
            inventory = state.inventory,
            usdBalance = state.usdBalance,
            onDismiss = { inspectingCategory = null },
            onRemovePart = { cat, gpuIdx ->
                onRemovePart(selectedRig.uid, cat, gpuIdx)
            },
            onInstallFromInventory = { partId, replaceIdx ->
                onInstallFromInventory(selectedRig.uid, partId, replaceIdx)
            },
            onBuyAndInstall = { part ->
                onBuyAndInstall(part, selectedRig.uid)
            },
        )
    }
}

@Composable
private fun DeskSlotsRow(
    state: MinerUiState,
    selectedSlot: Int,
    onSelectSlot: (Int) -> Unit,
) {
    Column {
        Text(
            text = "РАБОЧИЕ МЕСТА ДЛЯ ПК (1–4)",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(4) { idx ->
                val unlocked = state.isSlotUnlocked(idx)
                val rig = state.rigInSlot(idx)
                val isSelected = idx == selectedSlot
                val unlockCost = HardwareCatalog.SLOT_UNLOCK_COSTS[idx] ?: 0.0

                Column(
                    modifier = Modifier
                        .width(124.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) CarbonSurfaceElevated else CarbonSurface)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = when {
                                isSelected -> CyberCyan
                                rig?.shutdownReason != null && rig.shutdownReason != ShutdownReason.NONE -> ThermalRed
                                else -> CircuitBorder
                            },
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelectSlot(idx) }
                        .padding(10.dp)
                        .testTag("desk_slot_$idx"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "ПК #${idx + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) CyberCyan else TextPrimary,
                        )
                        if (!unlocked) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Закрыто",
                                tint = CryptoGold,
                                modifier = Modifier.size(14.dp),
                            )
                        } else if (rig != null) {
                            Text(
                                text = if (rig.isPoweredOn) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rig.isPoweredOn) MatrixGreen else TextSecondary,
                            )
                        }
                    }

                    if (!unlocked) {
                        Text(
                            text = formatUsd(unlockCost),
                            style = MaterialTheme.typography.labelMedium,
                            color = CryptoGold,
                        )
                    } else if (rig == null) {
                        Text(
                            text = "Свободно",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        Text(
                            text = rig.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${rig.currentTempC.toInt()}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rig.currentTempC >= 85f) ThermalRed else CyberCyan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualBoostButton(
    enabled: Boolean,
    boostRemainingSec: Float,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (boostRemainingSec > 0f) CryptoGold else CyberCyan,
            contentColor = ObsidianBg,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("manual_boost_button"),
    ) {
        Icon(imageVector = Icons.Filled.ElectricBolt, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (boostRemainingSec > 0f) {
                "РАЗГОН x2.5 АКТИВЕН (${String.format(java.util.Locale.US, "%.1f", boostRemainingSec)}с)"
            } else {
                "Ускорить майнинг (+хешрейт и x2.5 разгон)"
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComponentsGridOrSummary(
    selectedRig: OwnedPcRig,
    onInspectCategory: (PartCategory) -> Unit,
) {
    if (!selectedRig.isPrebuilt) {
        Text(
            text = "КОМПЛЕКТУЮЩИЕ ПК (нажмите для снятия/замены)",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            PartCategory.entries.forEach { cat ->
                val valueText = when (cat) {
                    PartCategory.GPU -> {
                        if (selectedRig.gpuPartIds.isEmpty()) "Не установлена"
                        else selectedRig.gpuPartIds.mapNotNull { HardwareCatalog.findPart(it)?.name?.removePrefix("NVIDIA GeForce ") }.joinToString(" + ")
                    }
                    PartCategory.CPU -> HardwareCatalog.findPart(selectedRig.cpuPartId)?.name ?: "Не установлен"
                    PartCategory.RAM -> HardwareCatalog.findPart(selectedRig.ramPartId)?.name ?: "Не установлена"
                    PartCategory.MOTHERBOARD -> HardwareCatalog.findPart(selectedRig.motherboardPartId)?.name ?: "Не установлена"
                    PartCategory.PSU -> HardwareCatalog.findPart(selectedRig.psuPartId)?.name ?: "Не установлен"
                    PartCategory.STORAGE -> HardwareCatalog.findPart(selectedRig.storagePartId)?.name ?: "Не установлен"
                    PartCategory.COOLER -> HardwareCatalog.findPart(selectedRig.coolerPartId)?.name ?: "Не установлен"
                    PartCategory.CASE -> HardwareCatalog.findPart(selectedRig.casePartId)?.name ?: "Не установлен"
                    PartCategory.THERMAL_PASTE -> HardwareCatalog.findPart(selectedRig.pastePartId)?.name ?: "Не нанесена"
                }

                val isMissing = (cat != PartCategory.GPU && valueText.startsWith("Не "))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth(0.47f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CarbonSurface)
                        .border(
                            1.dp,
                            if (isMissing) ThermalRed.copy(alpha = 0.7f) else CircuitBorder,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { onInspectCategory(cat) }
                        .padding(10.dp)
                        .testTag("slot_card_${cat.name.lowercase()}"),
                ) {
                    Text(
                        text = cat.shortTitleRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMissing) ThermalRed else CyberCyan,
                    )
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    } else {
        val spec = HardwareCatalog.findPrebuilt(selectedRig.prebuiltId)
        if (spec != null) {
            PrebuiltSpecsSummaryCard(spec = spec, osName = selectedRig.osName)
        }
    }
}

@Composable
private fun LockedSlotCard(
    slotIndex: Int,
    usdBalance: Double,
    onUnlockSlot: (Int) -> Unit,
) {
    val unlockCost = HardwareCatalog.SLOT_UNLOCK_COSTS[slotIndex] ?: 1000.0
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CryptoGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = CryptoGold,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = "Место под ПК #${slotIndex + 1} закрыто",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Text(
                text = "Откройте дополнительный слот на майнинг-столе, чтобы поставить ещё один компьютер и майнить одновременно.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Button(
                onClick = { onUnlockSlot(slotIndex) },
                enabled = usdBalance >= unlockCost,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CryptoGold,
                    contentColor = ObsidianBg,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("unlock_slot_button"),
            ) {
                Text(
                    text = "Открыть место #${slotIndex + 1} за ${formatUsd(unlockCost)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun EmptySlotCard(
    slotIndex: Int,
    onNavigateToTab: (AppTab) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CircuitBorder, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Computer,
                contentDescription = null,
                tint = CyberCyan,
                modifier = Modifier.size(42.dp),
            )
            Text(
                text = "Слот #${slotIndex + 1} свободен",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = "Установите сюда купленную готовую сборку или создайте кастомный ПК в разделе «Мои ПК».",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onNavigateToTab(AppTab.MY_PCS) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = ObsidianBg),
                ) {
                    Text("Выбрать из Моих ПК")
                }
                OutlinedButton(onClick = { onNavigateToTab(AppTab.PREBUILTS) }) {
                    Text("Купить сборку")
                }
            }
        }
    }
}

@Composable
private fun RigTelemetryCard(
    rig: OwnedPcRig,
    diagnostics: RigDiagnostics,
    boostActive: Boolean,
    onTogglePower: () -> Unit,
) {
    val mult = if (boostActive && rig.isPoweredOn) 2.5 else 1.0
    val tempFraction = ((rig.currentTempC - 20f) / 80f).coerceIn(0f, 1f)
    val tempColor = when {
        rig.currentTempC >= 88f -> ThermalRed
        rig.currentTempC >= 75f -> ThermalOrange
        else -> MatrixGreen
    }

    val powerFraction = if (diagnostics.psuCapacityWatts > 0) {
        (diagnostics.totalWatts.toFloat() / diagnostics.psuCapacityWatts.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val powerColor = when {
        diagnostics.isPsuOverloaded -> ThermalRed
        powerFraction >= 0.88f -> ThermalOrange
        else -> CyberCyan
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CircuitBorder, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rig.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "ОС: ${rig.osName} • ${formatBtc(diagnostics.btcPerMin * mult)} BTC/мин (${formatUsd(diagnostics.usdPerMin * mult)}/мин)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rig.isPoweredOn) CryptoGold else TextSecondary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = "Питание ПК",
                        tint = if (rig.isPoweredOn) MatrixGreen else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = rig.isPoweredOn,
                        onCheckedChange = { onTogglePower() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MatrixGreen,
                            checkedTrackColor = MatrixGreen.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.testTag("rig_power_switch"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Thermostat,
                            contentDescription = "Температура",
                            tint = tempColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${rig.currentTempC.toInt()}°C / 95°C",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                            color = tempColor,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { tempFraction },
                        color = tempColor,
                        trackColor = CarbonSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Питание",
                            tint = powerColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${diagnostics.totalWatts}W / ${diagnostics.psuCapacityWatts}W",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                            color = powerColor,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { powerFraction },
                        color = powerColor,
                        trackColor = CarbonSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun RigAlertBanner(
    rig: OwnedPcRig,
    diagnostics: RigDiagnostics,
) {
    val isCritical = rig.shutdownReason != ShutdownReason.NONE || diagnostics.compatibilityErrors.isNotEmpty()
    val bgColor = if (isCritical) ThermalRedContainer else CryptoGold.copy(alpha = 0.14f)
    val borderColor = if (isCritical) ThermalRed else ThermalOrange

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("rig_alert_banner"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (rig.shutdownReason != ShutdownReason.NONE) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = ThermalRed, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = rig.shutdownReason.labelRu,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = ThermalRed,
                )
            }
        }
        diagnostics.compatibilityErrors.forEach { err ->
            Text(text = "• $err", style = MaterialTheme.typography.bodySmall, color = ThermalRed)
        }
        diagnostics.warnings.forEach { warn ->
            Text(text = "• $warn", style = MaterialTheme.typography.bodySmall, color = ThermalOrange)
        }
    }
}

@Composable
private fun PrebuiltSpecsSummaryCard(spec: com.example.model.PrebuiltRigSpec, osName: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CircuitBorder, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "ХАРАКТЕРИСТИКИ ГОТОВОЙ СБОРКИ #${spec.number}",
                style = MaterialTheme.typography.labelMedium,
                color = CryptoGold,
            )
            Text("CPU: ${spec.cpuName}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("GPU: ${spec.gpuName}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("RAM: ${spec.ramName}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("Питание: ${spec.totalWatts}W / БП ${spec.psuWatts}W • Вентиляторов: ${spec.caseFans}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text("ОС: $osName", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

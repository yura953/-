package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.PlayerProgressEntity
import com.example.model.HardwareCatalog
import com.example.model.HardwarePart
import com.example.model.OwnedPcRig
import com.example.model.PartCategory
import com.example.model.PrebuiltRigSpec
import com.example.model.RigDiagnostics
import com.example.model.RigSimulationEngine
import com.example.model.ShutdownReason
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val titleRu: String) {
    MINING("Ферма"),
    SHOP("Магазин"),
    PREBUILTS("Сборки"),
    MY_PCS("Мои ПК"),
}

data class MinerUiState(
    val isLoading: Boolean = true,
    val selectedTab: AppTab = AppTab.MINING,
    val usdBalance: Double = 25.0,
    val btcBalance: Double = 0.0,
    val totalBtcMined: Double = 0.0,
    val totalUsdEarned: Double = 0.0,
    val unlockedSlotsMask: Int = 1,
    val autoExchangeBtc: Boolean = false,
    val selectedDeskSlot: Int = 0,
    val rigs: List<OwnedPcRig> = emptyList(),
    val diagnosticsByRigId: Map<String, RigDiagnostics> = emptyMap(),
    val inventory: Map<String, Int> = emptyMap(),
    val selectedShopCategory: PartCategory = PartCategory.GPU,
    val boostRemainingSec: Float = 0f,
    val totalBtcPerMin: Double = 0.0,
    val totalUsdPerMin: Double = 0.0,
    val totalPowerWatts: Int = 0,
) {
    fun isSlotUnlocked(slotIndex: Int): Boolean = (unlockedSlotsMask and (1 shl slotIndex)) != 0

    fun rigInSlot(slotIndex: Int): OwnedPcRig? = rigs.firstOrNull { it.deskSlotIndex == slotIndex }
}

class MinerGameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GameRepository(GameDatabase.getInstance(application).gameDao())

    private val _uiState = MutableStateFlow(MinerUiState())
    val uiState: StateFlow<MinerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var lastPersistTickCount = 0

    init {
        viewModelScope.launch {
            initializeGame()
            startSimulationLoop()
        }
    }

    private suspend fun initializeGame() {
        val progress = repository.getProgressOnce()
        var rigs = repository.getRigsOnce()
        val inventory = repository.getInventoryOnce()

        // Calculate offline earnings if away > 5 seconds
        val now = System.currentTimeMillis()
        val elapsedSec = ((now - progress.lastSavedAtMs) / 1000.0).coerceIn(0.0, 8 * 3600.0)
        var offlineBtc = 0.0
        var offlineUsd = 0.0
        if (elapsedSec > 5.0) {
            rigs = rigs.map { rig ->
                if (rig.isPoweredOn && rig.deskSlotIndex != null) {
                    val diag = RigSimulationEngine.analyzeRig(rig)
                    if (diag.isCompatible && !diag.isPsuOverloaded && diag.targetTempC < RigSimulationEngine.SHUTDOWN_TEMP_C) {
                        offlineBtc += diag.btcPerMin * (elapsedSec / 60.0)
                        offlineUsd += diag.usdPerMin * (elapsedSec / 60.0)
                        rig.copy(currentTempC = diag.targetTempC)
                    } else if (diag.isPsuOverloaded || diag.targetTempC >= RigSimulationEngine.SHUTDOWN_TEMP_C) {
                        rig.copy(
                            isPoweredOn = false,
                            shutdownReason = if (diag.isPsuOverloaded) ShutdownReason.PSU_OVERLOAD else ShutdownReason.OVERHEAT,
                        )
                    } else {
                        rig
                    }
                } else {
                    rig
                }
            }
        }

        val addedUsd = if (progress.autoExchangeBtc) offlineUsd else 0.0
        val addedBtc = if (progress.autoExchangeBtc) 0.0 else offlineBtc

        val updatedProgress = progress.copy(
            usdBalance = progress.usdBalance + addedUsd,
            btcBalance = progress.btcBalance + addedBtc,
            totalBtcMined = progress.totalBtcMined + offlineBtc,
            totalUsdEarned = progress.totalUsdEarned + addedUsd,
            lastSavedAtMs = now,
        )
        repository.saveProgress(updatedProgress)
        repository.saveRigs(rigs)

        val diagnostics = rigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) }
        _uiState.update {
            recalculateTotals(
                it.copy(
                    isLoading = false,
                    usdBalance = updatedProgress.usdBalance,
                    btcBalance = updatedProgress.btcBalance,
                    totalBtcMined = updatedProgress.totalBtcMined,
                    totalUsdEarned = updatedProgress.totalUsdEarned,
                    unlockedSlotsMask = updatedProgress.unlockedSlotsMask,
                    autoExchangeBtc = updatedProgress.autoExchangeBtc,
                    rigs = rigs,
                    diagnosticsByRigId = diagnostics,
                    inventory = inventory,
                )
            )
        }

        if (offlineBtc > 0.0000005) {
            val mins = (elapsedSec / 60.0).toInt().coerceAtLeast(1)
            _events.tryEmit("Офлайн-доход ($mins мин): +${formatBtc(offlineBtc)} BTC")
        }
    }

    private suspend fun startSimulationLoop() {
        val deltaSec = 0.5f
        while (true) {
            delay(500L)
            var earnedBtc = 0.0
            var earnedUsd = 0.0
            val alerts = mutableListOf<String>()

            _uiState.update { state ->
                val boostMult = if (state.boostRemainingSec > 0f) 2.5f else 1.0f
                val nextBoost = (state.boostRemainingSec - deltaSec).coerceAtLeast(0f)

                val nextRigs = state.rigs.map { rig ->
                    val step = RigSimulationEngine.stepRig(rig, deltaSec, boostMult)
                    earnedBtc += step.minedBtc
                    earnedUsd += step.minedUsd
                    if (step.eventMessage != null) {
                        alerts.add(step.eventMessage)
                    }
                    step.updatedRig
                }

                val addUsd = if (state.autoExchangeBtc) earnedUsd else 0.0
                val addBtc = if (state.autoExchangeBtc) 0.0 else earnedBtc

                val nextState = state.copy(
                    rigs = nextRigs,
                    usdBalance = state.usdBalance + addUsd,
                    btcBalance = state.btcBalance + addBtc,
                    totalBtcMined = state.totalBtcMined + earnedBtc,
                    totalUsdEarned = state.totalUsdEarned + addUsd,
                    boostRemainingSec = nextBoost,
                    diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
                )
                recalculateTotals(nextState)
            }

            alerts.forEach { _events.tryEmit(it) }

            lastPersistTickCount++
            if (lastPersistTickCount >= 6) { // Persist every 3 seconds
                lastPersistTickCount = 0
                persistCurrentState()
            }
        }
    }

    private fun recalculateTotals(state: MinerUiState): MinerUiState {
        var totalBtc = 0.0
        var totalUsd = 0.0
        var totalWatts = 0
        val boost = if (state.boostRemainingSec > 0f) 2.5 else 1.0
        state.rigs.forEach { rig ->
            if (rig.isPoweredOn && rig.deskSlotIndex != null) {
                val diag = state.diagnosticsByRigId[rig.uid] ?: RigSimulationEngine.analyzeRig(rig)
                if (diag.isCompatible && !diag.isPsuOverloaded) {
                    totalBtc += diag.btcPerMin * boost
                    totalUsd += diag.usdPerMin * boost
                    totalWatts += diag.totalWatts
                }
            }
        }
        return state.copy(
            totalBtcPerMin = totalBtc,
            totalUsdPerMin = totalUsd,
            totalPowerWatts = totalWatts,
        )
    }

    fun saveNow() {
        persistCurrentState()
    }

    private fun persistCurrentState() {
        val snap = _uiState.value
        if (snap.isLoading) return
        viewModelScope.launch {
            repository.saveProgress(
                PlayerProgressEntity(
                    id = 1,
                    usdBalance = snap.usdBalance,
                    btcBalance = snap.btcBalance,
                    totalBtcMined = snap.totalBtcMined,
                    totalUsdEarned = snap.totalUsdEarned,
                    unlockedSlotsMask = snap.unlockedSlotsMask,
                    autoExchangeBtc = snap.autoExchangeBtc,
                    lastSavedAtMs = System.currentTimeMillis(),
                )
            )
            repository.saveRigs(snap.rigs)
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectDeskSlot(slotIndex: Int) {
        _uiState.update { it.copy(selectedDeskSlot = slotIndex.coerceIn(0, 3)) }
    }

    fun selectShopCategory(category: PartCategory) {
        _uiState.update { it.copy(selectedShopCategory = category) }
    }

    fun toggleAutoExchange(enabled: Boolean) {
        _uiState.update { state ->
            if (enabled && state.btcBalance > 0.0) {
                val convertedUsd = state.btcBalance * HardwareCatalog.USD_PER_BTC
                state.copy(
                    autoExchangeBtc = true,
                    usdBalance = state.usdBalance + convertedUsd,
                    btcBalance = 0.0,
                    totalUsdEarned = state.totalUsdEarned + convertedUsd,
                )
            } else {
                state.copy(autoExchangeBtc = enabled)
            }
        }
        persistCurrentState()
    }

    fun sellAllBtc() {
        val btc = _uiState.value.btcBalance
        if (btc <= 0.00000001) {
            _events.tryEmit("Нет намайненного BTC для обмена")
            return
        }
        val usd = btc * HardwareCatalog.USD_PER_BTC
        _uiState.update {
            it.copy(
                btcBalance = 0.0,
                usdBalance = it.usdBalance + usd,
                totalUsdEarned = it.totalUsdEarned + usd,
            )
        }
        _events.tryEmit("Обменяно ${formatBtc(btc)} BTC → +${formatUsd(usd)}")
        persistCurrentState()
    }

    fun triggerManualMineTap() {
        val state = _uiState.value
        val activeRigs = state.rigs.filter { it.isPoweredOn && it.deskSlotIndex != null }
        if (activeRigs.isEmpty()) {
            _events.tryEmit("Включите хотя бы один ПК для майнинга!")
            return
        }
        // Instant 1.5 seconds worth of active farm income + activate 2.5x overclock boost for 4s
        val tapBtc = (state.totalBtcPerMin / 60.0) * 1.5
        val tapUsd = (state.totalUsdPerMin / 60.0) * 1.5
        _uiState.update { s ->
            val addUsd = if (s.autoExchangeBtc) tapUsd else 0.0
            val addBtc = if (s.autoExchangeBtc) 0.0 else tapBtc
            val next = s.copy(
                usdBalance = s.usdBalance + addUsd,
                btcBalance = s.btcBalance + addBtc,
                totalBtcMined = s.totalBtcMined + tapBtc,
                totalUsdEarned = s.totalUsdEarned + addUsd,
                boostRemainingSec = 4.0f,
            )
            recalculateTotals(next)
        }
    }

    fun unlockDeskSlot(slotIndex: Int) {
        val cost = HardwareCatalog.SLOT_UNLOCK_COSTS[slotIndex] ?: return
        val state = _uiState.value
        if (state.isSlotUnlocked(slotIndex)) return
        if (state.usdBalance < cost) {
            _events.tryEmit("Недостаточно средств: нужно ${formatUsd(cost)}")
            return
        }
        _uiState.update {
            it.copy(
                usdBalance = it.usdBalance - cost,
                unlockedSlotsMask = it.unlockedSlotsMask or (1 shl slotIndex),
                selectedDeskSlot = slotIndex,
            )
        }
        _events.tryEmit("Место под ПК #${slotIndex + 1} разблокировано!")
        persistCurrentState()
    }

    fun toggleRigPower(rigUid: String) {
        val state = _uiState.value
        val rig = state.rigs.firstOrNull { it.uid == rigUid } ?: return
        if (rig.deskSlotIndex == null) {
            _events.tryEmit("Сначала установите ПК на рабочий стол (слот 1–4)")
            return
        }
        if (rig.isPoweredOn) {
            updateSingleRig(rig.copy(isPoweredOn = false, shutdownReason = ShutdownReason.NONE))
            persistCurrentState()
            return
        }

        val diag = RigSimulationEngine.analyzeRig(rig)
        if (diag.isPsuOverloaded) {
            updateSingleRig(rig.copy(isPoweredOn = false, shutdownReason = ShutdownReason.PSU_OVERLOAD))
            _events.tryEmit("Перегрузка БП (${diag.totalWatts}W > ${diag.psuCapacityWatts}W)! Поставьте БП мощнее.")
            return
        }
        if (!diag.isCompatible) {
            updateSingleRig(rig.copy(isPoweredOn = false, shutdownReason = ShutdownReason.INCOMPATIBLE))
            _events.tryEmit(diag.compatibilityErrors.firstOrNull() ?: "Сборка несовместима!")
            return
        }
        if (rig.currentTempC >= RigSimulationEngine.SHUTDOWN_TEMP_C - 2f) {
            // Cool slightly below threshold on restart, but warn if still insufficient
            updateSingleRig(
                rig.copy(
                    isPoweredOn = true,
                    currentTempC = (rig.currentTempC - 8f).coerceAtLeast(45f),
                    shutdownReason = ShutdownReason.NONE,
                )
            )
        } else {
            updateSingleRig(rig.copy(isPoweredOn = true, shutdownReason = ShutdownReason.NONE))
        }
        if (diag.targetTempC >= RigSimulationEngine.SHUTDOWN_TEMP_C) {
            _events.tryEmit("Внимание: охлаждение слабое — ПК перегреется при нагрузке!")
        }
        persistCurrentState()
    }

    fun buyPart(part: HardwarePart, installIntoRigUid: String? = null) {
        val state = _uiState.value
        if (state.usdBalance < part.priceUsd) {
            _events.tryEmit("Недостаточно $: нужно ${formatUsd(part.priceUsd)}")
            return
        }

        if (installIntoRigUid != null) {
            val targetRig = state.rigs.firstOrNull { it.uid == installIntoRigUid }
            if (targetRig == null || targetRig.isPrebuilt) {
                _events.tryEmit("Выберите кастомный ПК для установки детали")
                return
            }
            val check = RigSimulationEngine.canInstallPart(targetRig, part)
            if (!check.canInstall) {
                _events.tryEmit(check.reason ?: "Деталь несовместима с текущей сборкой")
                return
            }
            // Deduct cash, put part into inventory temporarily, then install
            _uiState.update { s ->
                val newQty = (s.inventory[part.id] ?: 0) + 1
                s.copy(
                    usdBalance = s.usdBalance - part.priceUsd,
                    inventory = s.inventory + (part.id to newQty),
                )
            }
            installPartFromInventory(installIntoRigUid, part.id)
            return
        }

        val newQty = (state.inventory[part.id] ?: 0) + 1
        _uiState.update {
            it.copy(
                usdBalance = it.usdBalance - part.priceUsd,
                inventory = it.inventory + (part.id to newQty),
            )
        }
        viewModelScope.launch { repository.setInventoryQuantity(part.id, newQty) }
        _events.tryEmit("Куплено на склад: ${part.name}")
        persistCurrentState()
    }

    fun installPartFromInventory(
        rigUid: String,
        partId: String,
        replaceGpuIndex: Int? = null,
    ) {
        val state = _uiState.value
        val rig = state.rigs.firstOrNull { it.uid == rigUid } ?: return
        val part = HardwareCatalog.findPart(partId) ?: return
        val ownedQty = state.inventory[partId] ?: 0
        if (ownedQty <= 0) {
            _events.tryEmit("Нет на складе: ${part.name}")
            return
        }
        val check = RigSimulationEngine.canInstallPart(rig, part, replaceGpuIndex)
        if (!check.canInstall) {
            _events.tryEmit(check.reason ?: "Несовместимо")
            return
        }

        var removedPartId: String? = null
        val updatedRig = when (part.category) {
            PartCategory.CPU -> {
                removedPartId = rig.cpuPartId
                rig.copy(cpuPartId = part.id)
            }
            PartCategory.MOTHERBOARD -> {
                removedPartId = rig.motherboardPartId
                rig.copy(motherboardPartId = part.id)
            }
            PartCategory.RAM -> {
                removedPartId = rig.ramPartId
                rig.copy(ramPartId = part.id)
            }
            PartCategory.PSU -> {
                removedPartId = rig.psuPartId
                rig.copy(psuPartId = part.id)
            }
            PartCategory.STORAGE -> {
                removedPartId = rig.storagePartId
                rig.copy(storagePartId = part.id)
            }
            PartCategory.COOLER -> {
                removedPartId = rig.coolerPartId
                rig.copy(coolerPartId = part.id)
            }
            PartCategory.CASE -> {
                removedPartId = rig.casePartId
                rig.copy(casePartId = part.id)
            }
            PartCategory.THERMAL_PASTE -> {
                removedPartId = rig.pastePartId
                rig.copy(pastePartId = part.id)
            }
            PartCategory.GPU -> {
                val list = rig.gpuPartIds.toMutableList()
                if (replaceGpuIndex != null && replaceGpuIndex in list.indices) {
                    removedPartId = list[replaceGpuIndex]
                    list[replaceGpuIndex] = part.id
                } else {
                    list.add(part.id)
                }
                rig.copy(gpuPartIds = list)
            }
        }

        val diag = RigSimulationEngine.analyzeRig(updatedRig)
        val finalRig = if (updatedRig.isPoweredOn && (!diag.isCompatible || diag.isPsuOverloaded)) {
            updatedRig.copy(
                isPoweredOn = false,
                shutdownReason = if (diag.isPsuOverloaded) ShutdownReason.PSU_OVERLOAD else ShutdownReason.INCOMPATIBLE,
            )
        } else {
            updatedRig.copy(shutdownReason = ShutdownReason.NONE)
        }

        val newInv = state.inventory.toMutableMap()
        val decQty = (newInv[part.id] ?: 1) - 1
        if (decQty <= 0) newInv.remove(part.id) else newInv[part.id] = decQty
        if (removedPartId != null) {
            newInv[removedPartId] = (newInv[removedPartId] ?: 0) + 1
        }

        viewModelScope.launch {
            repository.setInventoryQuantity(part.id, newInv[part.id] ?: 0)
            if (removedPartId != null) {
                repository.setInventoryQuantity(removedPartId, newInv[removedPartId] ?: 0)
            }
        }

        _uiState.update { s ->
            val nextRigs = s.rigs.map { if (it.uid == finalRig.uid) finalRig else it }
            val nextState = s.copy(
                rigs = nextRigs,
                inventory = newInv,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
            recalculateTotals(nextState)
        }
        _events.tryEmit("Установлено: ${part.name}")
        persistCurrentState()
    }

    fun removePartFromRig(rigUid: String, category: PartCategory, gpuIndex: Int = 0) {
        val state = _uiState.value
        val rig = state.rigs.firstOrNull { it.uid == rigUid } ?: return
        if (rig.isPrebuilt) {
            _events.tryEmit("Готовую сборку нельзя разбирать")
            return
        }

        var removedId: String? = null
        val updatedRig = when (category) {
            PartCategory.CPU -> {
                removedId = rig.cpuPartId
                rig.copy(cpuPartId = null)
            }
            PartCategory.MOTHERBOARD -> {
                removedId = rig.motherboardPartId
                rig.copy(motherboardPartId = null)
            }
            PartCategory.RAM -> {
                removedId = rig.ramPartId
                rig.copy(ramPartId = null)
            }
            PartCategory.PSU -> {
                removedId = rig.psuPartId
                rig.copy(psuPartId = null)
            }
            PartCategory.STORAGE -> {
                removedId = rig.storagePartId
                rig.copy(storagePartId = null)
            }
            PartCategory.COOLER -> {
                removedId = rig.coolerPartId
                rig.copy(coolerPartId = null)
            }
            PartCategory.CASE -> {
                removedId = rig.casePartId
                rig.copy(casePartId = null)
            }
            PartCategory.THERMAL_PASTE -> {
                removedId = rig.pastePartId
                rig.copy(pastePartId = null)
            }
            PartCategory.GPU -> {
                val list = rig.gpuPartIds.toMutableList()
                if (gpuIndex in list.indices) {
                    removedId = list.removeAt(gpuIndex)
                }
                rig.copy(gpuPartIds = list)
            }
        }

        if (removedId == null) return

        val diag = RigSimulationEngine.analyzeRig(updatedRig)
        val finalRig = if (updatedRig.isPoweredOn && (!diag.isCompatible || diag.isPsuOverloaded)) {
            updatedRig.copy(
                isPoweredOn = false,
                shutdownReason = ShutdownReason.INCOMPATIBLE,
            )
        } else {
            updatedRig
        }

        val newInv = state.inventory.toMutableMap()
        val newQty = (newInv[removedId] ?: 0) + 1
        newInv[removedId] = newQty

        viewModelScope.launch { repository.setInventoryQuantity(removedId, newQty) }

        val partName = HardwareCatalog.findPart(removedId)?.name ?: "Деталь"
        _uiState.update { s ->
            val nextRigs = s.rigs.map { if (it.uid == finalRig.uid) finalRig else it }
            val nextState = s.copy(
                rigs = nextRigs,
                inventory = newInv,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
            recalculateTotals(nextState)
        }
        _events.tryEmit("Снято на склад: $partName")
        persistCurrentState()
    }

    fun sellSparePart(partId: String) {
        val state = _uiState.value
        val qty = state.inventory[partId] ?: 0
        if (qty <= 0) return
        val part = HardwareCatalog.findPart(partId) ?: return
        val refund = part.priceUsd * 0.5
        val newInv = state.inventory.toMutableMap()
        if (qty - 1 <= 0) newInv.remove(partId) else newInv[partId] = qty - 1

        viewModelScope.launch { repository.setInventoryQuantity(partId, newInv[partId] ?: 0) }
        _uiState.update {
            it.copy(
                usdBalance = it.usdBalance + refund,
                inventory = newInv,
            )
        }
        _events.tryEmit("Продано: ${part.name} (+${formatUsd(refund)})")
        persistCurrentState()
    }

    fun buyPrebuiltRig(spec: PrebuiltRigSpec) {
        val state = _uiState.value
        if (state.usdBalance < spec.priceUsd) {
            _events.tryEmit("Недостаточно средств: нужно ${formatUsd(spec.priceUsd)}")
            return
        }

        // Find an empty unlocked desk slot if available
        val freeSlot = (0..3).firstOrNull { slot ->
            state.isSlotUnlocked(slot) && state.rigInSlot(slot) == null
        }

        val newRig = OwnedPcRig(
            uid = "pb_${spec.number}_${UUID.randomUUID().toString().take(6)}",
            displayName = "#${spec.number} ${spec.name}",
            isPrebuilt = true,
            prebuiltId = spec.id,
            deskSlotIndex = freeSlot,
            isPoweredOn = freeSlot != null,
            currentTempC = if (freeSlot != null) 46f else 26f,
            shutdownReason = ShutdownReason.NONE,
            osName = spec.osName,
        )

        _uiState.update { s ->
            val nextRigs = s.rigs + newRig
            val nextState = s.copy(
                usdBalance = s.usdBalance - spec.priceUsd,
                rigs = nextRigs,
                selectedDeskSlot = freeSlot ?: s.selectedDeskSlot,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
            recalculateTotals(nextState)
        }
        val whereMsg = if (freeSlot != null) "и установлен в слот #${freeSlot + 1}" else "в «Мои компьютеры»"
        _events.tryEmit("Куплен ПК ${spec.name} $whereMsg!")
        persistCurrentState()
    }

    fun createEmptyCustomRig() {
        val count = _uiState.value.rigs.count { !it.isPrebuilt } + 1
        val newRig = OwnedPcRig(
            uid = "custom_${UUID.randomUUID().toString().take(8)}",
            displayName = "Кастомный ПК #$count",
            isPrebuilt = false,
            deskSlotIndex = null,
            isPoweredOn = false,
            currentTempC = RigSimulationEngine.AMBIENT_TEMP_C,
            osName = "Windows 11 64-bit",
        )
        _uiState.update { s ->
            val nextRigs = s.rigs + newRig
            s.copy(
                rigs = nextRigs,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
        }
        _events.tryEmit("Создан пустой корпус «${newRig.displayName}» — установите детали!")
        persistCurrentState()
    }

    fun assignRigToDeskSlot(rigUid: String, targetSlotIndex: Int) {
        val state = _uiState.value
        if (!state.isSlotUnlocked(targetSlotIndex)) {
            _events.tryEmit("Слот #${targetSlotIndex + 1} ещё закрыт!")
            return
        }
        val targetRig = state.rigs.firstOrNull { it.uid == rigUid } ?: return
        val diag = RigSimulationEngine.analyzeRig(targetRig)

        _uiState.update { s ->
            val nextRigs = s.rigs.map { r ->
                when {
                    r.uid == rigUid -> r.copy(
                        deskSlotIndex = targetSlotIndex,
                        isPoweredOn = diag.isCompatible && !diag.isPsuOverloaded,
                        shutdownReason = ShutdownReason.NONE,
                    )
                    r.deskSlotIndex == targetSlotIndex -> r.copy(
                        deskSlotIndex = null,
                        isPoweredOn = false,
                    )
                    else -> r
                }
            }
            val nextState = s.copy(
                rigs = nextRigs,
                selectedDeskSlot = targetSlotIndex,
                selectedTab = AppTab.MINING,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
            recalculateTotals(nextState)
        }
        _events.tryEmit("${targetRig.displayName} → установлен в слот #${targetSlotIndex + 1}")
        persistCurrentState()
    }

    fun unassignRigFromSlot(rigUid: String) {
        val rig = _uiState.value.rigs.firstOrNull { it.uid == rigUid } ?: return
        updateSingleRig(rig.copy(deskSlotIndex = null, isPoweredOn = false))
        _events.tryEmit("${rig.displayName} перемещён в «Мои компьютеры»")
        persistCurrentState()
    }

    private fun updateSingleRig(updated: OwnedPcRig) {
        _uiState.update { s ->
            val nextRigs = s.rigs.map { if (it.uid == updated.uid) updated else it }
            val nextState = s.copy(
                rigs = nextRigs,
                diagnosticsByRigId = nextRigs.associate { it.uid to RigSimulationEngine.analyzeRig(it) },
            )
            recalculateTotals(nextState)
        }
    }
}

fun formatUsd(amount: Double): String {
    return when {
        amount >= 1000.0 -> String.format(java.util.Locale.US, "$%,.0f", amount)
        amount >= 100.0 -> String.format(java.util.Locale.US, "$%.1f", amount)
        else -> String.format(java.util.Locale.US, "$%.2f", amount)
    }
}

fun formatBtc(btc: Double): String {
    return String.format(java.util.Locale.US, "%.6f", btc)
}

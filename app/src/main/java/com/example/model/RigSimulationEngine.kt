package com.example.model

import kotlin.math.abs
import kotlin.math.max

object RigSimulationEngine {

    const val AMBIENT_TEMP_C = 24f
    const val SHUTDOWN_TEMP_C = 95f
    const val WARNING_TEMP_C = 83f

    fun analyzeRig(rig: OwnedPcRig): RigDiagnostics {
        if (rig.isPrebuilt) {
            val spec = HardwareCatalog.findPrebuilt(rig.prebuiltId)
            if (spec != null) {
                val loadRatio = spec.totalWatts.toFloat() / max(1, spec.psuWatts).toFloat()
                val targetTemp = (46f + loadRatio * 24f).coerceIn(48f, 76f)
                return RigDiagnostics(
                    isCompatible = true,
                    compatibilityErrors = emptyList(),
                    warnings = emptyList(),
                    btcPerMin = spec.btcPerMin,
                    usdPerMin = spec.usdPerMin,
                    totalWatts = spec.totalWatts,
                    psuCapacityWatts = spec.psuWatts,
                    isPsuOverloaded = false,
                    effectiveCoolingWatts = spec.coolingCapacityWatts.toFloat(),
                    heatLoadWatts = spec.totalWatts.toFloat(),
                    targetTempC = targetTemp,
                    isOverheatRisk = false,
                    maxGpuSlots = spec.gpuCount,
                )
            }
        }

        val cpu = HardwareCatalog.findPart(rig.cpuPartId)
        val mobo = HardwareCatalog.findPart(rig.motherboardPartId)
        val ram = HardwareCatalog.findPart(rig.ramPartId)
        val gpus = rig.gpuPartIds.mapNotNull { HardwareCatalog.findPart(it) }
        val psu = HardwareCatalog.findPart(rig.psuPartId)
        val storage = HardwareCatalog.findPart(rig.storagePartId)
        val cooler = HardwareCatalog.findPart(rig.coolerPartId)
        val pcCase = HardwareCatalog.findPart(rig.casePartId)
        val paste = HardwareCatalog.findPart(rig.pastePartId)

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (mobo == null) errors.add("Нет материнской платы")
        if (cpu == null) errors.add("Нет процессора (CPU)")
        if (ram == null) errors.add("Нет оперативной памяти (RAM)")
        if (psu == null) errors.add("Нет блока питания (PSU)")
        if (storage == null) errors.add("Нет накопителя (HDD/SSD)")
        if (cooler == null) errors.add("Нет кулера / охлаждения")
        if (pcCase == null) errors.add("Нет корпуса ПК")
        if (paste == null) errors.add("Не нанесена термопаста")

        if (mobo != null && cpu != null && mobo.socket != cpu.socket) {
            errors.add("Сокет CPU (${cpu.socket?.label}) ≠ плате (${mobo.socket?.label})")
        }
        if (mobo != null && ram != null && mobo.ramType != ram.ramType) {
            errors.add("Память ${ram.ramType?.label} ≠ плате (${mobo.ramType?.label})")
        }

        val moboGpuSlots = mobo?.maxGpuSlots ?: 1
        val caseGpuSlots = pcCase?.maxGpuSlots ?: 1
        val maxGpuSlots = minOf(moboGpuSlots, caseGpuSlots)

        if (gpus.size > maxGpuSlots) {
            errors.add("Слишком много видеокарт (${gpus.size} из $maxGpuSlots доступных слотов)")
        }
        if (gpus.isEmpty()) {
            warnings.add("Нет видеокарты — майнинг идёт только на CPU и RAM")
        }

        val gpuWatts = gpus.sumOf { it.tdpWatts }
        val totalWatts = (cpu?.tdpWatts ?: 0) +
            gpuWatts +
            (mobo?.tdpWatts ?: 0) +
            (ram?.tdpWatts ?: 0) +
            (storage?.tdpWatts ?: 0) +
            (cooler?.tdpWatts ?: 0) +
            (pcCase?.tdpWatts ?: 0)

        val psuCapacity = psu?.psuWattage ?: 0
        val isPsuOverloaded = psu != null && totalWatts > psuCapacity
        if (isPsuOverloaded) {
            errors.add("Перегрузка БП: ${totalWatts}W > ${psuCapacity}W")
        } else if (psu != null && totalWatts > psuCapacity * 0.90f) {
            warnings.add("БП загружен на ${(totalWatts * 100 / max(1, psuCapacity))}%")
        }

        // Thermal simulation:
        // Paste conductivity (1.5 .. 14.2 W/mK) acts as transfer efficiency multiplier (0.72 .. 1.25)
        val conductivity = paste?.thermalConductivity ?: 0f
        val pasteEfficiency = if (conductivity <= 0f) {
            0.35f
        } else {
            (0.68f + (conductivity / 14.2f) * 0.57f).coerceIn(0.68f, 1.25f)
        }

        val coolerBase = (cooler?.coolingWatts ?: 0).toFloat()
        val caseAirflow = (pcCase?.fanCount ?: 0) * 26f
        val effectiveCooling = (coolerBase * pasteEfficiency) + caseAirflow

        // Heat load = CPU TDP + GPU TDP * 0.92 (GPUs have built-in fans) + 15W base
        val heatLoad = (cpu?.tdpWatts ?: 0).toFloat() + (gpuWatts * 0.92f) + 15f

        val ratio = if (effectiveCooling <= 1f) 3.0f else heatLoad / effectiveCooling
        val targetTempC = when {
            ratio <= 0.55f -> 42f + ratio * 22f // ~42-54 C
            ratio <= 0.85f -> 54f + (ratio - 0.55f) * 55f // ~54-70.5 C
            ratio <= 1.00f -> 70.5f + (ratio - 0.85f) * 110f // ~70.5-87 C
            else -> 87f + (ratio - 1.00f) * 48f // climbs past 95 C -> overheat shutdown!
        }.coerceIn(AMBIENT_TEMP_C, 118f)

        val isOverheatRisk = targetTempC >= WARNING_TEMP_C
        if (targetTempC >= SHUTDOWN_TEMP_C) {
            warnings.add("Критическое охлаждение! При майнинге температура достигнет ${targetTempC.toInt()}°C")
        } else if (isOverheatRisk) {
            warnings.add("Высокая температура (${targetTempC.toInt()}°C) — улучшите кулер, корпус или термопасту")
        }

        val btcPerMin = (cpu?.btcPerMin ?: 0.0) +
            (ram?.btcPerMin ?: 0.0) +
            gpus.sumOf { it.btcPerMin }

        val usdPerMin = (cpu?.usdPerMin ?: 0.0) +
            (ram?.usdPerMin ?: 0.0) +
            gpus.sumOf { it.usdPerMin }

        return RigDiagnostics(
            isCompatible = errors.isEmpty(),
            compatibilityErrors = errors,
            warnings = warnings,
            btcPerMin = btcPerMin,
            usdPerMin = usdPerMin,
            totalWatts = totalWatts,
            psuCapacityWatts = psuCapacity,
            isPsuOverloaded = isPsuOverloaded,
            effectiveCoolingWatts = effectiveCooling,
            heatLoadWatts = heatLoad,
            targetTempC = targetTempC,
            isOverheatRisk = isOverheatRisk,
            maxGpuSlots = maxGpuSlots,
        )
    }

    fun canInstallPart(
        rig: OwnedPcRig,
        newPart: HardwarePart,
        replaceGpuIndex: Int? = null,
    ): CompatibilityCheckResult {
        if (rig.isPrebuilt) {
            return CompatibilityCheckResult(false, "Готовую сборку нельзя модифицировать вручную")
        }

        val currentMobo = HardwareCatalog.findPart(rig.motherboardPartId)
        val currentCpu = HardwareCatalog.findPart(rig.cpuPartId)
        val currentRam = HardwareCatalog.findPart(rig.ramPartId)
        val currentCase = HardwareCatalog.findPart(rig.casePartId)

        return when (newPart.category) {
            PartCategory.CPU -> {
                if (currentMobo != null && newPart.socket != currentMobo.socket) {
                    CompatibilityCheckResult(
                        false,
                        "Несовместимо: CPU (${newPart.socket?.label}) не подходит к плате ${currentMobo.name} (${currentMobo.socket?.label})"
                    )
                } else {
                    CompatibilityCheckResult(true)
                }
            }
            PartCategory.RAM -> {
                if (currentMobo != null && newPart.ramType != currentMobo.ramType) {
                    CompatibilityCheckResult(
                        false,
                        "Несовместимо: ${newPart.ramType?.label} не подходит к плате ${currentMobo.name} (${currentMobo.ramType?.label})"
                    )
                } else {
                    CompatibilityCheckResult(true)
                }
            }
            PartCategory.MOTHERBOARD -> {
                if (currentCpu != null && newPart.socket != currentCpu.socket) {
                    CompatibilityCheckResult(
                        false,
                        "Несовместимо: плата (${newPart.socket?.label}) не подходит к CPU ${currentCpu.name} (${currentCpu.socket?.label}). Снимите CPU сначала."
                    )
                } else if (currentRam != null && newPart.ramType != currentRam.ramType) {
                    CompatibilityCheckResult(
                        false,
                        "Несовместимо: плата (${newPart.ramType?.label}) не подходит к RAM ${currentRam.name} (${currentRam.ramType?.label}). Снимите RAM сначала."
                    )
                } else if (rig.gpuPartIds.size > newPart.maxGpuSlots) {
                    CompatibilityCheckResult(
                        false,
                        "В корпусе/сборке установлено ${rig.gpuPartIds.size} GPU, а плата поддерживает максимум ${newPart.maxGpuSlots}"
                    )
                } else {
                    CompatibilityCheckResult(true)
                }
            }
            PartCategory.CASE -> {
                if (rig.gpuPartIds.size > newPart.maxGpuSlots) {
                    CompatibilityCheckResult(
                        false,
                        "Корпус вмещает до ${newPart.maxGpuSlots} GPU, а установлено ${rig.gpuPartIds.size}"
                    )
                } else {
                    CompatibilityCheckResult(true)
                }
            }
            PartCategory.GPU -> {
                val maxSlots = minOf(currentMobo?.maxGpuSlots ?: 1, currentCase?.maxGpuSlots ?: 1)
                if (replaceGpuIndex == null && rig.gpuPartIds.size >= maxSlots) {
                    CompatibilityCheckResult(
                        false,
                        "Нет свободных слотов GPU (макс. $maxSlots для текущей платы и корпуса)"
                    )
                } else {
                    CompatibilityCheckResult(true)
                }
            }
            else -> CompatibilityCheckResult(true)
        }
    }

    data class SimulationStepResult(
        val updatedRig: OwnedPcRig,
        val minedBtc: Double,
        val minedUsd: Double,
        val eventMessage: String? = null,
    )

    fun stepRig(
        rig: OwnedPcRig,
        deltaSeconds: Float,
        manualBoostMultiplier: Float = 1f,
    ): SimulationStepResult {
        val diag = analyzeRig(rig)

        // If rig isn't assigned to a desk slot, it cannot mine and cools toward ambient
        if (rig.deskSlotIndex == null) {
            val cooled = moveToward(rig.currentTempC, AMBIENT_TEMP_C, 4.5f * deltaSeconds)
            return SimulationStepResult(
                updatedRig = rig.copy(isPoweredOn = false, currentTempC = cooled),
                minedBtc = 0.0,
                minedUsd = 0.0,
            )
        }

        if (!rig.isPoweredOn) {
            val cooled = moveToward(rig.currentTempC, AMBIENT_TEMP_C, 4.2f * deltaSeconds)
            return SimulationStepResult(
                updatedRig = rig.copy(currentTempC = cooled),
                minedBtc = 0.0,
                minedUsd = 0.0,
            )
        }

        // Powered ON checks:
        if (diag.isPsuOverloaded) {
            return SimulationStepResult(
                updatedRig = rig.copy(
                    isPoweredOn = false,
                    shutdownReason = ShutdownReason.PSU_OVERLOAD,
                ),
                minedBtc = 0.0,
                minedUsd = 0.0,
                eventMessage = "${rig.displayName}: отключён из-за перегрузки БП (${diag.totalWatts}W > ${diag.psuCapacityWatts}W)!",
            )
        }

        if (!diag.isCompatible) {
            return SimulationStepResult(
                updatedRig = rig.copy(
                    isPoweredOn = false,
                    shutdownReason = ShutdownReason.INCOMPATIBLE,
                ),
                minedBtc = 0.0,
                minedUsd = 0.0,
                eventMessage = "${rig.displayName}: сборка несовместима или неполная!",
            )
        }

        // Calculate new temperature
        val boostHeat = if (manualBoostMultiplier > 1f) 3.5f else 0f
        val desiredTemp = (diag.targetTempC + boostHeat).coerceAtMost(118f)
        val ratePerSec = if (desiredTemp > rig.currentTempC) {
            // Heats up faster when severely under-cooled so player feels the thermal danger
            if (diag.targetTempC >= SHUTDOWN_TEMP_C) 5.5f else 2.8f
        } else {
            2.4f
        }
        val nextTemp = moveToward(rig.currentTempC, desiredTemp, ratePerSec * deltaSeconds)

        if (nextTemp >= SHUTDOWN_TEMP_C) {
            return SimulationStepResult(
                updatedRig = rig.copy(
                    isPoweredOn = false,
                    currentTempC = nextTemp,
                    shutdownReason = ShutdownReason.OVERHEAT,
                ),
                minedBtc = 0.0,
                minedUsd = 0.0,
                eventMessage = "${rig.displayName}: ПЕРЕГРЕВ (${nextTemp.toInt()}°C)! Майнинг остановлен.",
            )
        }

        // Earn crypto proportionally to deltaSeconds
        val minuteFraction = (deltaSeconds / 60.0) * manualBoostMultiplier.toDouble()
        val minedBtc = diag.btcPerMin * minuteFraction
        val minedUsd = diag.usdPerMin * minuteFraction

        return SimulationStepResult(
            updatedRig = rig.copy(
                currentTempC = nextTemp,
                shutdownReason = ShutdownReason.NONE,
            ),
            minedBtc = minedBtc,
            minedUsd = minedUsd,
        )
    }

    private fun moveToward(current: Float, target: Float, maxDelta: Float): Float {
        val diff = target - current
        return if (abs(diff) <= maxDelta) target else current + if (diff > 0f) maxDelta else -maxDelta
    }
}

package com.example

import com.example.model.HardwareCatalog
import com.example.model.PartCategory
import com.example.model.RigSimulationEngine
import com.example.model.ShutdownReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RigSimulationEngineTest {

    @Test
    fun starterPc2013_producesExactStarterRateAndRunsSafely() {
        val starter = HardwareCatalog.createStarterPc2013()
        val diag = RigSimulationEngine.analyzeRig(starter)

        assertTrue(diag.isCompatible)
        assertFalse(diag.isPsuOverloaded)
        assertEquals(0.000010, diag.btcPerMin, 1e-9)
        assertEquals(1.00, diag.usdPerMin, 1e-4)
        assertTrue(diag.targetTempC < RigSimulationEngine.SHUTDOWN_TEMP_C)
    }

    @Test
    fun catalog_containsAll90PartsAnd30PrebuiltBuilds() {
        PartCategory.entries.forEach { cat ->
            assertEquals("Expected 10 parts in $cat", 10, HardwareCatalog.partsForCategory(cat).size)
        }
        assertEquals(30, HardwareCatalog.prebuiltRigs.size)
        assertEquals(0.014220, HardwareCatalog.prebuiltRigs.last().btcPerMin, 1e-9)
        assertEquals(1422.0, HardwareCatalog.prebuiltRigs.last().usdPerMin, 1e-4)
    }

    @Test
    fun psuOverload_shutsDownRigAndHaltsMining() {
        val rig = HardwareCatalog.createStarterPc2013().copy(
            gpuPartIds = listOf("gpu_rtx_5090"), // 575W GPU on 400W PSU
            psuPartId = "psu_400w",
            isPoweredOn = true,
        )
        val diag = RigSimulationEngine.analyzeRig(rig)
        assertTrue(diag.isPsuOverloaded)
        assertFalse(diag.isCompatible)

        val step = RigSimulationEngine.stepRig(rig, 1.0f)
        assertFalse(step.updatedRig.isPoweredOn)
        assertEquals(ShutdownReason.PSU_OVERLOAD, step.updatedRig.shutdownReason)
        assertEquals(0.0, step.minedBtc, 1e-12)
    }

    @Test
    fun insufficientCooling_causesOverheatShutdown() {
        val rig = HardwareCatalog.createStarterPc2013().copy(
            gpuPartIds = listOf("gpu_rtx_4070"), // 200W GPU
            psuPartId = "psu_corsair_750",        // plenty of PSU power (750W)
            coolerPartId = "cool_intel_stock",    // tiny stock cooler (90W)
            pastePartId = "paste_generic",        // poor 1.5 W/mK paste
            casePartId = "case_basic_office",     // 1 fan
            isPoweredOn = true,
            currentTempC = 88f,
        )
        val diag = RigSimulationEngine.analyzeRig(rig)
        assertFalse(diag.isPsuOverloaded)
        assertTrue(diag.targetTempC >= RigSimulationEngine.SHUTDOWN_TEMP_C)

        var current = rig
        repeat(10) {
            current = RigSimulationEngine.stepRig(current, 1.0f).updatedRig
        }
        assertFalse(current.isPoweredOn)
        assertEquals(ShutdownReason.OVERHEAT, current.shutdownReason)
    }

    @Test
    fun incompatibleSocketOrRam_isRejected() {
        val starter = HardwareCatalog.createStarterPc2013() // ASUS H61 (LGA 1155, DDR3)
        val ryzen9 = HardwareCatalog.findPart("cpu_ryzen_9_9950x")!! // AM5
        val ddr5 = HardwareCatalog.findPart("ram_ddr5_64gb")!!

        assertFalse(RigSimulationEngine.canInstallPart(starter, ryzen9).canInstall)
        assertFalse(RigSimulationEngine.canInstallPart(starter, ddr5).canInstall)
    }
}

package com.example.data

import com.example.model.HardwareCatalog
import com.example.model.OwnedPcRig
import com.example.model.ShutdownReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: GameDao) {

    val progressFlow: Flow<PlayerProgressEntity?> = dao.observeProgress()

    val inventoryFlow: Flow<Map<String, Int>> = dao.observeInventory().map { list ->
        list.associate { it.partId to it.quantity }
    }

    val rigsFlow: Flow<List<OwnedPcRig>> = dao.observeRigs().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureInitialized() {
        if (dao.getProgressOnce() == null) {
            dao.upsertProgress(PlayerProgressEntity())
        }
        if (dao.getRigsOnce().isEmpty()) {
            val starter = HardwareCatalog.createStarterPc2013()
            dao.upsertRig(starter.toEntity(sortOrder = 0))
        }
    }

    suspend fun getProgressOnce(): PlayerProgressEntity {
        ensureInitialized()
        return dao.getProgressOnce() ?: PlayerProgressEntity()
    }

    suspend fun getRigsOnce(): List<OwnedPcRig> {
        ensureInitialized()
        return dao.getRigsOnce().map { it.toDomain() }
    }

    suspend fun getInventoryOnce(): Map<String, Int> {
        return dao.getInventoryOnce().filter { it.quantity > 0 }.associate { it.partId to it.quantity }
    }

    suspend fun saveProgress(progress: PlayerProgressEntity) {
        dao.upsertProgress(progress)
    }

    suspend fun saveRig(rig: OwnedPcRig, sortOrder: Int = 0) {
        dao.upsertRig(rig.toEntity(sortOrder))
    }

    suspend fun saveRigs(rigs: List<OwnedPcRig>) {
        dao.upsertRigs(rigs.mapIndexed { idx, rig -> rig.toEntity(idx) })
    }

    suspend fun setInventoryQuantity(partId: String, quantity: Int) {
        dao.upsertInventoryPart(InventoryPartEntity(partId, quantity.coerceAtLeast(0)))
    }

    suspend fun deleteRig(uid: String) {
        dao.deleteRig(uid)
    }

    private fun OwnedRigEntity.toDomain(): OwnedPcRig = OwnedPcRig(
        uid = uid,
        displayName = displayName,
        isPrebuilt = isPrebuilt,
        prebuiltId = prebuiltId,
        deskSlotIndex = deskSlotIndex,
        isPoweredOn = isPoweredOn,
        currentTempC = currentTempC,
        shutdownReason = runCatching { ShutdownReason.valueOf(shutdownReasonName) }
            .getOrDefault(ShutdownReason.NONE),
        osName = osName,
        cpuPartId = cpuPartId,
        motherboardPartId = motherboardPartId,
        ramPartId = ramPartId,
        gpuPartIds = gpuPartIdsCsv.split(",").filter { it.isNotBlank() },
        psuPartId = psuPartId,
        storagePartId = storagePartId,
        coolerPartId = coolerPartId,
        casePartId = casePartId,
        pastePartId = pastePartId,
    )

    private fun OwnedPcRig.toEntity(sortOrder: Int): OwnedRigEntity = OwnedRigEntity(
        uid = uid,
        displayName = displayName,
        isPrebuilt = isPrebuilt,
        prebuiltId = prebuiltId,
        deskSlotIndex = deskSlotIndex,
        isPoweredOn = isPoweredOn,
        currentTempC = currentTempC,
        shutdownReasonName = shutdownReason.name,
        osName = osName,
        cpuPartId = cpuPartId,
        motherboardPartId = motherboardPartId,
        ramPartId = ramPartId,
        gpuPartIdsCsv = gpuPartIds.joinToString(","),
        psuPartId = psuPartId,
        storagePartId = storagePartId,
        coolerPartId = coolerPartId,
        casePartId = casePartId,
        pastePartId = pastePartId,
        sortOrder = sortOrder,
    )
}

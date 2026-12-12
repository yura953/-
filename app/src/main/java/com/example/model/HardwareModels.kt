package com.example.model

enum class PartCategory(
    val titleRu: String,
    val shortTitleRu: String,
    val roleDescriptionRu: String,
    val minesCrypto: Boolean,
) {
    GPU("Видеокарты (GPU)", "Видеокарта", "Основной доход BTC/мин", true),
    CPU("Процессоры (CPU)", "Процессор", "Доход BTC/мин и сокет", true),
    RAM("Оперативная память", "ОЗУ (RAM)", "Доход BTC/мин и тип DDR", true),
    MOTHERBOARD("Материнские платы", "Плата", "Совместимость деталей и слоты GPU", false),
    PSU("Блоки питания (PSU)", "Блок питания", "Питание и защита от перегрузки", false),
    STORAGE("Накопители (HDD/SSD)", "Накопитель", "Хранение ОС и софта майнера", false),
    COOLER("Охлаждение (Кулер)", "Кулер / СЖО", "Отвод тепла от CPU и снижение °C", false),
    CASE("Корпуса ПК", "Корпус", "Воздушный поток и число слотов", false),
    THERMAL_PASTE("Термопаста", "Термопаста", "Эффективность теплопередачи (W/mK)", false),
}

enum class SocketType(val label: String) {
    LGA_1155("LGA 1155"),
    LGA_1150("LGA 1150"),
    LGA_1151("LGA 1151"),
    LGA_1700("LGA 1700"),
    AM4("AM4"),
    AM5("AM5"),
}

enum class RamType(val label: String) {
    DDR3("DDR3"),
    DDR4("DDR4"),
    DDR5("DDR5"),
}

enum class ShutdownReason(val labelRu: String) {
    NONE(""),
    PSU_OVERLOAD("Перегрузка БП! Мощность деталей превышает лимит блока питания."),
    OVERHEAT("Перегрев (≥95°C)! Недостаточное охлаждение — майнинг остановлен."),
    INCOMPATIBLE("Несовместимые или отсутствующие комплектующие."),
}

data class HardwarePart(
    val id: String,
    val category: PartCategory,
    val name: String,
    val year: Int,
    val priceUsd: Double,
    val specLine: String,
    val secondarySpecLine: String,
    val btcPerMin: Double = 0.0,
    val usdPerMin: Double = 0.0,
    val tdpWatts: Int = 0,
    val psuWattage: Int = 0,
    val coolingWatts: Int = 0,
    val fanCount: Int = 0,
    val thermalConductivity: Float = 0f,
    val socket: SocketType? = null,
    val ramType: RamType? = null,
    val maxGpuSlots: Int = 1,
    val tier: Int = 1,
)

data class PrebuiltRigSpec(
    val number: Int,
    val id: String,
    val name: String,
    val cpuName: String,
    val gpuName: String,
    val gpuCount: Int,
    val ramName: String,
    val priceUsd: Double,
    val btcPerMin: Double,
    val usdPerMin: Double,
    val totalWatts: Int,
    val psuWatts: Int,
    val coolingCapacityWatts: Int,
    val caseFans: Int,
    val osName: String = "Windows 11 Pro 64-bit",
)

data class OwnedPcRig(
    val uid: String,
    val displayName: String,
    val isPrebuilt: Boolean,
    val prebuiltId: String? = null,
    val deskSlotIndex: Int? = null, // 0, 1, 2, 3 or null if in "Мои компьютеры" storage
    val isPoweredOn: Boolean = false,
    val currentTempC: Float = 26f,
    val shutdownReason: ShutdownReason = ShutdownReason.NONE,
    val osName: String = "Windows 7 64-bit",
    val cpuPartId: String? = null,
    val motherboardPartId: String? = null,
    val ramPartId: String? = null,
    val gpuPartIds: List<String> = emptyList(),
    val psuPartId: String? = null,
    val storagePartId: String? = null,
    val coolerPartId: String? = null,
    val casePartId: String? = null,
    val pastePartId: String? = null,
)

data class RigDiagnostics(
    val isCompatible: Boolean,
    val compatibilityErrors: List<String>,
    val warnings: List<String>,
    val btcPerMin: Double,
    val usdPerMin: Double,
    val totalWatts: Int,
    val psuCapacityWatts: Int,
    val isPsuOverloaded: Boolean,
    val effectiveCoolingWatts: Float,
    val heatLoadWatts: Float,
    val targetTempC: Float,
    val isOverheatRisk: Boolean,
    val maxGpuSlots: Int,
)

data class CompatibilityCheckResult(
    val canInstall: Boolean,
    val reason: String? = null,
)

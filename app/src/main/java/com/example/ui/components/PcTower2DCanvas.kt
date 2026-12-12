package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HardwareCatalog
import com.example.model.OwnedPcRig
import com.example.model.PartCategory
import com.example.model.RigDiagnostics
import com.example.model.ShutdownReason
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CircuitBorder
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ThermalOrange
import com.example.ui.theme.ThermalRed
import kotlin.math.min

@Composable
fun PcTower2DCanvas(
    rig: OwnedPcRig,
    diagnostics: RigDiagnostics,
    boostActive: Boolean,
    onTapCategory: (PartCategory) -> Unit,
    modifier: Modifier = Modifier,
    canvasHeight: Dp = 320.dp,
) {
    val transition = rememberInfiniteTransition(label = "pc_fans")
    val fanAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (boostActive) 400 else 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fan_rotation",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "led_pulse",
    )
    val particleProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (boostActive) 1100 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "hash_particles",
    )

    val effectiveAngle = if (rig.isPoweredOn) fanAngle else 0f
    val ledAlpha = if (rig.isPoweredOn) pulse else 0.12f

    val casePart = HardwareCatalog.findPart(rig.casePartId)
    val moboPart = HardwareCatalog.findPart(rig.motherboardPartId)
    val cpuPart = HardwareCatalog.findPart(rig.cpuPartId)
    val coolerPart = HardwareCatalog.findPart(rig.coolerPartId)
    val ramPart = HardwareCatalog.findPart(rig.ramPartId)
    val psuPart = HardwareCatalog.findPart(rig.psuPartId)
    val storagePart = HardwareCatalog.findPart(rig.storagePartId)
    val pastePart = HardwareCatalog.findPart(rig.pastePartId)
    val prebuiltSpec = HardwareCatalog.findPrebuilt(rig.prebuiltId)

    val gpuCount = if (rig.isPrebuilt) (prebuiltSpec?.gpuCount ?: 1) else rig.gpuPartIds.size
    val caseFans = if (rig.isPrebuilt) (prebuiltSpec?.caseFans ?: 2) else (casePart?.fanCount ?: 0)
    val isWaterCooled = (coolerPart?.tier ?: 0) >= 7 || (prebuiltSpec?.number ?: 0) >= 14

    val thermalColor = when {
        rig.shutdownReason == ShutdownReason.OVERHEAT || rig.currentTempC >= 90f -> ThermalRed
        rig.currentTempC >= 78f -> ThermalOrange
        rig.isPoweredOn -> CyberCyan
        else -> CircuitBorder
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(canvasHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianBg)
            .border(1.5.dp, thermalColor.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
            .testTag("pc_2d_canvas"),
    ) {
        // High-res workshop backdrop
        Image(
            painter = painterResource(id = R.drawable.img_mining_desk_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = 0.45f),
                            ObsidianBg.copy(alpha = 0.84f),
                        )
                    )
                ),
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle HD blueprint grid
            val gridStep = 36f
            var gx = 0f
            while (gx < w) {
                drawLine(
                    color = CyberCyan.copy(alpha = 0.045f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f,
                )
                gx += gridStep
            }
            var gy = 0f
            while (gy < h) {
                drawLine(
                    color = CyberCyan.copy(alpha = 0.045f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f,
                )
                gy += gridStep
            }

            // Case silhouette centered
            val caseW = min(w * 0.60f, h * 1.15f)
            val caseH = h * 0.88f
            val caseLeft = (w - caseW) / 2f
            val caseTop = (h - caseH) / 2f

            // Outer case glow when powered on or overheating
            if (rig.isPoweredOn || rig.shutdownReason != ShutdownReason.NONE) {
                drawRoundRect(
                    color = thermalColor.copy(alpha = ledAlpha * 0.22f),
                    topLeft = Offset(caseLeft - 8f, caseTop - 8f),
                    size = Size(caseW + 16f, caseH + 16f),
                    cornerRadius = CornerRadius(22f, 22f),
                )
            }

            // Main PC Chassis
            val caseBodyColor = when {
                rig.isPrebuilt && (prebuiltSpec?.number ?: 0) >= 20 -> Color(0xFF141E33)
                (casePart?.tier ?: 1) >= 6 -> Color(0xFF151C2C)
                else -> Color(0xFF1B2130)
            }
            drawRoundRect(
                color = caseBodyColor,
                topLeft = Offset(caseLeft, caseTop),
                size = Size(caseW, caseH),
                cornerRadius = CornerRadius(16f, 16f),
            )
            drawRoundRect(
                color = thermalColor.copy(alpha = 0.9f),
                topLeft = Offset(caseLeft, caseTop),
                size = Size(caseW, caseH),
                cornerRadius = CornerRadius(16f, 16f),
                style = Stroke(width = 3.5f),
            )

            // Front intake fans (right side of interior)
            val visibleFrontFans = caseFans.coerceIn(0, 3)
            for (i in 0 until visibleFrontFans) {
                val fanRadius = caseH * 0.088f
                val cx = caseLeft + caseW - fanRadius - 14f
                val cy = caseTop + 34f + i * (fanRadius * 2.25f)
                drawFan(
                    center = Offset(cx, cy),
                    radius = fanRadius,
                    angle = effectiveAngle + i * 35f,
                    bladeColor = if (rig.isPoweredOn) CyberCyan else TextMuted,
                    glowAlpha = ledAlpha,
                )
            }

            // Motherboard PCB with trace lines
            val moboLeft = caseLeft + 18f
            val moboTop = caseTop + 18f
            val moboW = caseW * 0.67f
            val moboH = caseH * 0.64f
            if (rig.isPrebuilt || moboPart != null) {
                drawRoundRect(
                    color = Color(0xFF0E2235),
                    topLeft = Offset(moboLeft, moboTop),
                    size = Size(moboW, moboH),
                    cornerRadius = CornerRadius(10f, 10f),
                )
                // PCB gold/cyan circuit traces
                for (t in 1..4) {
                    val ty = moboTop + moboH * (0.18f * t)
                    drawLine(
                        color = Color(0xFF1E496B),
                        start = Offset(moboLeft + 8f, ty),
                        end = Offset(moboLeft + moboW - 8f, ty),
                        strokeWidth = 1.5f,
                    )
                }
                drawRoundRect(
                    color = Color(0xFF28557A),
                    topLeft = Offset(moboLeft, moboTop),
                    size = Size(moboW, moboH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 2.2f),
                )
            }

            // CPU + Cooler + Paste
            val cpuCenter = Offset(moboLeft + moboW * 0.36f, moboTop + moboH * 0.30f)
            if (rig.isPrebuilt || cpuPart != null || coolerPart != null) {
                val coolerR = min(moboW, moboH) * 0.18f
                if (rig.isPrebuilt || pastePart != null) {
                    drawCircle(
                        color = if (rig.currentTempC >= 85f) ThermalRed.copy(alpha = 0.45f)
                        else CyberCyan.copy(alpha = if (rig.isPoweredOn) 0.28f else 0.08f),
                        radius = coolerR * 1.28f,
                        center = cpuCenter,
                    )
                }
                if (isWaterCooled) {
                    // AIO Pump + cooling tubes to top radiator
                    drawLine(
                        color = Color(0xFF263B59),
                        start = Offset(cpuCenter.x - 4f, cpuCenter.y - coolerR),
                        end = Offset(caseLeft + caseW * 0.42f, caseTop + 14f),
                        strokeWidth = 6f,
                    )
                    drawLine(
                        color = Color(0xFF263B59),
                        start = Offset(cpuCenter.x + 8f, cpuCenter.y - coolerR),
                        end = Offset(caseLeft + caseW * 0.56f, caseTop + 14f),
                        strokeWidth = 6f,
                    )
                    drawRoundRect(
                        color = Color(0xFF1F304D),
                        topLeft = Offset(cpuCenter.x - coolerR, cpuCenter.y - coolerR),
                        size = Size(coolerR * 2f, coolerR * 2f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                    drawCircle(
                        color = CyberCyan.copy(alpha = ledAlpha),
                        radius = coolerR * 0.58f,
                        center = cpuCenter,
                        style = Stroke(width = 3.5f),
                    )
                } else {
                    drawFan(
                        center = cpuCenter,
                        radius = coolerR,
                        angle = effectiveAngle * 1.3f,
                        bladeColor = if (rig.isPoweredOn) MatrixGreen else TextMuted,
                        glowAlpha = ledAlpha,
                    )
                }
            }

            // RAM sticks
            if (rig.isPrebuilt || ramPart != null) {
                val ramStartX = moboLeft + moboW * 0.64f
                val ramTop = moboTop + moboH * 0.13f
                val stickCount = if ((ramPart?.tier ?: 1) >= 5 || rig.isPrebuilt) 4 else 2
                for (i in 0 until stickCount) {
                    val rx = ramStartX + i * 10f
                    drawRoundRect(
                        color = if (rig.isPoweredOn) CyberCyan.copy(alpha = 0.88f * ledAlpha) else Color(0xFF2B4159),
                        topLeft = Offset(rx, ramTop),
                        size = Size(6f, moboH * 0.34f),
                        cornerRadius = CornerRadius(2.5f, 2.5f),
                    )
                }
            }

            // GPUs
            val displayedGpus = gpuCount.coerceAtMost(4)
            val gpuStartY = moboTop + moboH * 0.53f
            val gpuHeight = (moboH * 0.165f).coerceAtLeast(20f)
            for (g in 0 until displayedGpus) {
                val gy = gpuStartY + g * (gpuHeight + 6f)
                if (gy + gpuHeight < caseTop + caseH - 44f) {
                    drawRoundRect(
                        color = Color(0xFF1C283D),
                        topLeft = Offset(moboLeft + 6f, gy),
                        size = Size(moboW * 0.94f, gpuHeight),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawRoundRect(
                        color = if (rig.isPoweredOn) CryptoGold.copy(alpha = 0.95f * ledAlpha) else Color(0xFF3E4E6B),
                        topLeft = Offset(moboLeft + 6f, gy),
                        size = Size(moboW * 0.94f, gpuHeight),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2.2f),
                    )
                    val gFanR = gpuHeight * 0.34f
                    drawFan(
                        center = Offset(moboLeft + moboW * 0.32f, gy + gpuHeight / 2f),
                        radius = gFanR,
                        angle = effectiveAngle * 1.5f,
                        bladeColor = if (rig.isPoweredOn) CryptoGold else TextMuted,
                        glowAlpha = ledAlpha,
                    )
                    drawFan(
                        center = Offset(moboLeft + moboW * 0.66f, gy + gpuHeight / 2f),
                        radius = gFanR,
                        angle = effectiveAngle * 1.5f,
                        bladeColor = if (rig.isPoweredOn) CryptoGold else TextMuted,
                        glowAlpha = ledAlpha,
                    )
                }
            }

            // PSU Shroud + power cables
            val psuW = caseW * 0.44f
            val psuH = caseH * 0.16f
            val psuTop = caseTop + caseH - psuH - 14f
            if (rig.isPrebuilt || psuPart != null) {
                val psuColor = if (diagnostics.isPsuOverloaded || rig.shutdownReason == ShutdownReason.PSU_OVERLOAD) {
                    ThermalRed.copy(alpha = 0.72f)
                } else {
                    Color(0xFF1A2233)
                }
                // Power cable trace from PSU to GPU/Mobo
                drawLine(
                    color = if (diagnostics.isPsuOverloaded) ThermalRed else Color(0xFF334155),
                    start = Offset(caseLeft + psuW * 0.75f, psuTop),
                    end = Offset(moboLeft + moboW * 0.82f, gpuStartY + gpuHeight * 0.5f),
                    strokeWidth = 3.5f,
                )
                drawRoundRect(
                    color = psuColor,
                    topLeft = Offset(caseLeft + 14f, psuTop),
                    size = Size(psuW, psuH),
                    cornerRadius = CornerRadius(7f, 7f),
                )
                drawRoundRect(
                    color = if (diagnostics.isPsuOverloaded) ThermalRed else Color(0xFF37486B),
                    topLeft = Offset(caseLeft + 14f, psuTop),
                    size = Size(psuW, psuH),
                    cornerRadius = CornerRadius(7f, 7f),
                    style = Stroke(width = 2.2f),
                )
                drawCircle(
                    color = when {
                        diagnostics.isPsuOverloaded -> ThermalRed
                        rig.isPoweredOn -> MatrixGreen
                        else -> TextMuted
                    },
                    radius = 5f,
                    center = Offset(caseLeft + 28f, psuTop + psuH / 2f),
                )
            }

            // Storage Bay
            if (rig.isPrebuilt || storagePart != null) {
                val stoW = caseW * 0.34f
                val stoH = caseH * 0.12f
                drawRoundRect(
                    color = Color(0xFF172738),
                    topLeft = Offset(caseLeft + caseW - stoW - 14f, psuTop + 4f),
                    size = Size(stoW, stoH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawCircle(
                    color = if (rig.isPoweredOn) CyberCyan.copy(alpha = ledAlpha) else TextMuted,
                    radius = 4f,
                    center = Offset(caseLeft + caseW - stoW - 4f, psuTop + 4f + stoH / 2f),
                )
            }

            // Animated rising crypto hash sparks while mining
            if (rig.isPoweredOn && diagnostics.isCompatible && !diagnostics.isPsuOverloaded) {
                for (p in 0 until 6) {
                    val phase = (particleProgress + p * 0.165f) % 1f
                    val px = caseLeft + caseW * (0.18f + (p % 5) * 0.15f)
                    val py = caseTop + caseH * (0.75f - phase * 0.65f)
                    val alpha = (1f - phase) * 0.75f
                    drawCircle(
                        color = if (p % 2 == 0) CryptoGold.copy(alpha = alpha) else CyberCyan.copy(alpha = alpha),
                        radius = if (boostActive) 4.5f else 3f,
                        center = Offset(px, py),
                    )
                }
            }
        }

        // Interactive hotspot overlays for custom PCs
        if (!rig.isPrebuilt) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HotspotChip("CPU", cpuPart?.name?.substringAfterLast(" ") ?: "Пусто") {
                        onTapCategory(PartCategory.CPU)
                    }
                    HotspotChip("ОЗУ", ramPart?.specLine?.substringBefore(" •") ?: "Пусто") {
                        onTapCategory(PartCategory.RAM)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HotspotChip("Кулер", coolerPart?.name?.take(12) ?: "Пусто") {
                        onTapCategory(PartCategory.COOLER)
                    }
                    HotspotChip(
                        "GPU x$gpuCount",
                        HardwareCatalog.findPart(rig.gpuPartIds.firstOrNull())?.name?.removePrefix("NVIDIA GeForce ") ?: "Нет GPU",
                    ) {
                        onTapCategory(PartCategory.GPU)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HotspotChip("БП", psuPart?.let { "${it.psuWattage}W" } ?: "Пусто") {
                        onTapCategory(PartCategory.PSU)
                    }
                    HotspotChip("Корпус", casePart?.let { "${it.fanCount} вент." } ?: "Пусто") {
                        onTapCategory(PartCategory.CASE)
                    }
                }
            }
        } else if (prebuiltSpec != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .background(CarbonSurface.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .border(1.dp, CryptoGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${prebuiltSpec.gpuCount}x GPU • ${prebuiltSpec.osName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CryptoGold,
                )
            }
        }
    }
}

@Composable
private fun HotspotChip(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CarbonSurface.copy(alpha = 0.85f))
            .border(1.dp, CircuitBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = CyberCyan,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
        )
    }
}

private val TextMuted = Color(0xFF475569)

private fun DrawScope.drawFan(
    center: Offset,
    radius: Float,
    angle: Float,
    bladeColor: Color,
    glowAlpha: Float,
) {
    drawCircle(
        color = Color(0xFF0A0E17),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = bladeColor.copy(alpha = 0.45f + glowAlpha * 0.4f),
        radius = radius,
        center = center,
        style = Stroke(width = 2.2f),
    )
    rotate(degrees = angle, pivot = center) {
        for (b in 0 until 4) {
            rotate(degrees = b * 90f, pivot = center) {
                drawLine(
                    color = bladeColor.copy(alpha = 0.9f),
                    start = center,
                    end = Offset(center.x + radius * 0.78f, center.y),
                    strokeWidth = (radius * 0.28f).coerceAtLeast(2.2f),
                )
            }
        }
    }
    drawCircle(
        color = bladeColor,
        radius = radius * 0.22f,
        center = center,
    )
}

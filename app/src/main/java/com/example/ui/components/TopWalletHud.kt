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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.CircuitBorder
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.CryptoGoldContainer
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.MonoFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MinerUiState
import com.example.viewmodel.formatBtc
import com.example.viewmodel.formatUsd

@Composable
fun TopWalletHud(
    state: MinerUiState,
    onSellBtc: () -> Unit,
    onToggleAutoExchange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CarbonSurface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "БАЛАНС USD",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = formatUsd(state.usdBalance),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFont),
                        color = MatrixGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_usd_balance"),
                    )
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CurrencyBitcoin,
                            contentDescription = "Bitcoin кошелёк",
                            tint = CryptoGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${formatBtc(state.btcBalance)} BTC",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = CryptoGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hud_btc_balance"),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    if (!state.autoExchangeBtc) {
                        FilledTonalButton(
                            onClick = onSellBtc,
                            enabled = state.btcBalance > 0.00000001,
                            contentPadding = ButtonDefaults.ContentPadding,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CryptoGoldContainer,
                                contentColor = CryptoGold,
                            ),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("sell_btc_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Обменять",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonSurfaceElevated, RoundedCornerShape(10.dp))
                    .border(1.dp, CircuitBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "+${formatBtc(state.totalBtcPerMin)} BTC/м",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan,
                        maxLines = 1,
                    )
                    Text(
                        text = "(${formatUsd(state.totalUsdPerMin)}/м)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Потребление",
                        tint = CryptoGold,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${state.totalPowerWatts}W",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Авто-$",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Switch(
                        checked = state.autoExchangeBtc,
                        onCheckedChange = onToggleAutoExchange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MatrixGreen,
                            checkedTrackColor = MatrixGreen.copy(alpha = 0.3f),
                        ),
                        modifier = Modifier
                            .scale(0.75f)
                            .height(24.dp)
                            .testTag("auto_exchange_switch"),
                    )
                }
            }
        }
    }
}

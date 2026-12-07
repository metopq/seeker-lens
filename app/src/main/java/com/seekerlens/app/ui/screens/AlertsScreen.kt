package com.seekerlens.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.seekerlens.app.model.PriceAlertRule
import com.seekerlens.app.ui.components.CoinGeckoAttributionFooter
import com.seekerlens.app.ui.components.Formatters
import com.seekerlens.app.ui.theme.BorderSubtle
import com.seekerlens.app.ui.theme.ObsidianBg
import com.seekerlens.app.ui.theme.RiskCaution
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.SurfaceDark
import com.seekerlens.app.ui.theme.TextPrimary
import com.seekerlens.app.ui.theme.TextSecondary
import com.seekerlens.app.viewmodel.MainViewState

@Composable
fun AlertsScreen(
    state: MainViewState,
    onToggleAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onCheckAlertsNow: () -> Unit,
    onSelectMint: (String) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Price & Liquidity Alerts", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("WorkManager checks CoinGecko every 15m", color = TextSecondary, fontSize = 12.sp)
            }
            Button(
                onClick = onCheckAlertsNow,
                enabled = !state.isCheckingAlerts && state.alerts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SolanaMint, contentColor = ObsidianBg)
            ) {
                Text(if (state.isCheckingAlerts) "Checking..." else "Check Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RiskCaution.copy(alpha = 0.14f))
                    .border(1.dp, RiskCaution, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Enable notifications for Seeker price alerts.",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Allow", fontSize = 12.sp)
                }
            }
        }

        if (state.alerts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = SolanaMint)
                    Text("No active alerts yet", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        "Scan any token and tap 'Set Alert' to watch price targets or DEX liquidity drops.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.alerts, key = { it.id }) { rule ->
                    AlertRuleCard(
                        rule = rule,
                        onToggle = { onToggleAlert(rule.id) },
                        onDelete = { onDeleteAlert(rule.id) },
                        onClick = { onSelectMint(rule.mint) }
                    )
                }
            }
        }

        CoinGeckoAttributionFooter(
            sourceLabel = "Alert price & liquidity feeds powered by CoinGecko"
        )
    }
}

@Composable
private fun AlertRuleCard(
    rule: PriceAlertRule,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceDark)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("${rule.symbol} (${rule.name})", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            val dir = if (rule.triggerAbove) ">=" else "<="
            Text(
                text = "Target $dir ${Formatters.formatUsdPrice(rule.targetPriceUsd)}" +
                    (rule.minLiquidityUsd?.let { " • Liq < ${Formatters.formatCompactUsd(it)}" } ?: ""),
                color = SolanaMint,
                fontSize = 12.sp
            )
            rule.lastCheckedPriceUsd?.let {
                Text("Last seen: ${Formatters.formatUsdPrice(it)}", color = TextSecondary, fontSize = 11.sp)
            }
        }
        Switch(checked = rule.isEnabled, onCheckedChange = { onToggle() })
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete alert", tint = TextSecondary)
        }
    }
}

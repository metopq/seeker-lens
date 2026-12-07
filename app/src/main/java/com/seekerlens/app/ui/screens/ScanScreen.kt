package com.seekerlens.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seekerlens.app.model.RiskSeverity
import com.seekerlens.app.model.SafetyVerdict
import com.seekerlens.app.model.SolanaCluster
import com.seekerlens.app.model.TokenSecurityReport
import com.seekerlens.app.ui.components.CoinGeckoAttributionFooter
import com.seekerlens.app.ui.components.Formatters
import com.seekerlens.app.ui.components.OhlcvSparkline
import com.seekerlens.app.ui.components.QrScannerDialog
import com.seekerlens.app.ui.theme.BorderSubtle
import com.seekerlens.app.ui.theme.CoinGeckoLime
import com.seekerlens.app.ui.theme.ObsidianBg
import com.seekerlens.app.ui.theme.RiskCaution
import com.seekerlens.app.ui.theme.RiskDanger
import com.seekerlens.app.ui.theme.RiskSafe
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.SolanaPurple
import com.seekerlens.app.ui.theme.SurfaceDark
import com.seekerlens.app.ui.theme.SurfaceElevated
import com.seekerlens.app.ui.theme.TextPrimary
import com.seekerlens.app.ui.theme.TextSecondary
import com.seekerlens.app.viewmodel.MainViewState
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

private data class TokenPreset(val symbol: String, val mint: String)

private val PRESET_TOKENS = listOf(
    TokenPreset("BONK", "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"),
    TokenPreset("JUP", "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"),
    TokenPreset("WIF", "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm"),
    TokenPreset("POPCAT", "7GCihgDB8fe6KNjn2MYtkzZcRjQy3t9GHdC8uHYmW2hr"),
    TokenPreset("FARTCOIN", "9BB6NFEcjBCtnNLFko2FqVQBq8HHM13kCyYcdQbgpump")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    state: MainViewState,
    intentSender: ActivityResultSender?,
    onMintInputChange: (String) -> Unit,
    onScanMint: (String) -> Unit,
    onScanRawInput: (String) -> Unit,
    onCreateAlert: (TokenSecurityReport, Double, Boolean, Double?) -> Unit,
    onRequestQuote: (String, Int, Double) -> Unit,
    onExecuteSwap: () -> Unit,
    onStampMemo: (TokenSecurityReport) -> Unit,
    onConnectWallet: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showCameraScanner by remember { mutableStateOf(false) }
    var alertDialogReport by remember { mutableStateOf<TokenSecurityReport?>(null) }
    var swapDialogReport by remember { mutableStateOf<TokenSecurityReport?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search + Camera QR Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Scan Before You Buy",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = state.mintInput,
                onValueChange = onMintInputChange,
                label = { Text("Solana Token Mint or URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    Row {
                        IconButton(onClick = {
                            clipboard.getText()?.text?.let(onScanRawInput)
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Paste mint", tint = TextSecondary)
                        }
                        IconButton(onClick = { showCameraScanner = true }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Camera QR scan", tint = SolanaMint)
                        }
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onScanMint(state.mintInput) },
                    enabled = !state.isScanning,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SolanaMint, contentColor = ObsidianBg)
                ) {
                    Text(if (state.isScanning) "Scanning..." else "Scan Token", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showCameraScanner = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera QR")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PRESET_TOKENS.forEach { preset ->
                    FilterChip(
                        selected = state.mintInput == preset.mint,
                        onClick = { onScanMint(preset.mint) },
                        label = { Text(preset.symbol, fontSize = 12.sp) }
                    )
                }
            }
        }

        if (state.isScanning) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceDark)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = SolanaMint)
                    Text("Fetching CoinGecko security, holder & pool telemetry...", color = TextSecondary, fontSize = 13.sp)
                }
            }
        }

        state.scanError?.let { err ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RiskDanger.copy(alpha = 0.14f))
                    .border(1.dp, RiskDanger, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text("Scan Failed", color = RiskDanger, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(err, color = TextPrimary, fontSize = 13.sp)
            }
        }

        state.currentReport?.let { report ->
            TokenReportContent(
                report = report,
                state = state,
                intentSender = intentSender,
                onRefresh = { onScanMint(report.address) },
                onOpenAlertDialog = { alertDialogReport = report },
                onOpenSwapDialog = {
                    swapDialogReport = report
                    onRequestQuote(report.address, report.decimals, 0.05)
                },
                onStampMemo = { onStampMemo(report) },
                onConnectWallet = onConnectWallet,
                onOpenExplorerTx = { sig ->
                    val url = "https://explorer.solana.com/tx/$sig${state.cluster.explorerQuery}"
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        }
    }

    if (showCameraScanner) {
        QrScannerDialog(
            onDismiss = { showCameraScanner = false },
            onMintScanned = { mint ->
                showCameraScanner = false
                onScanMint(mint)
            }
        )
    }

    alertDialogReport?.let { report ->
        CreateAlertDialog(
            report = report,
            onDismiss = { alertDialogReport = null },
            onSave = { targetPrice, above, minLiq ->
                onCreateAlert(report, targetPrice, above, minLiq)
                alertDialogReport = null
            }
        )
    }

    swapDialogReport?.let { report ->
        JupiterSwapDialog(
            report = report,
            state = state,
            intentSender = intentSender,
            onDismiss = { swapDialogReport = null },
            onRefreshQuote = { solAmt -> onRequestQuote(report.address, report.decimals, solAmt) },
            onExecuteSwap = onExecuteSwap,
            onConnectWallet = onConnectWallet
        )
    }
}

@Composable
private fun TokenReportContent(
    report: TokenSecurityReport,
    state: MainViewState,
    intentSender: ActivityResultSender?,
    onRefresh: () -> Unit,
    onOpenAlertDialog: () -> Unit,
    onOpenSwapDialog: () -> Unit,
    onStampMemo: () -> Unit,
    onConnectWallet: () -> Unit,
    onOpenExplorerTx: (String) -> Unit
) {
    val verdictColor = when (report.safetyVerdict) {
        SafetyVerdict.SAFE -> RiskSafe
        SafetyVerdict.CAUTION -> RiskCaution
        SafetyVerdict.HIGH_RISK -> RiskDanger
    }

    // Token Header + Verdict Banner
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, verdictColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!report.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = report.imageUrl,
                    contentDescription = report.symbol,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SolanaPurple.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(report.symbol.take(3), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${report.name} (${report.symbol})",
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (report.gtVerified) {
                        Icon(Icons.Default.Verified, contentDescription = "Verified", tint = CoinGeckoLime, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = Formatters.shortAddress(report.address),
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = TextSecondary)
            }
        }

        // Price Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text("Spot Price", color = TextSecondary, fontSize = 12.sp)
                Text(
                    text = Formatters.formatUsdPrice(report.priceUsd),
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            val delta = report.priceChange24hPct
            val deltaColor = if ((delta ?: 0.0) >= 0.0) RiskSafe else RiskDanger
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(deltaColor.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "24h ${Formatters.formatPct(delta)}",
                    color = deltaColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        // Safety Verdict Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(verdictColor.copy(alpha = 0.12f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VERDICT: ${report.safetyVerdict.title}",
                    color = verdictColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Safety ${report.riskScore}/100",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            LinearProgressIndicator(
                progress = report.riskScore / 100f,
                color = verdictColor,
                trackColor = SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(report.safetyVerdict.subtitle, color = TextSecondary, fontSize = 12.sp)
        }

        // Key Metrics Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Liquidity", Formatters.formatCompactUsd(report.totalReserveUsd), Modifier.weight(1f))
            MetricTile("24h Vol", Formatters.formatCompactUsd(report.volume24hUsd), Modifier.weight(1f))
            MetricTile("MCap / FDV", Formatters.formatCompactUsd(report.marketCapUsd ?: report.fdvUsd), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Holders", report.holderCount?.let { "%,d".format(it) } ?: "—", Modifier.weight(1f))
            MetricTile("Top 10 %", report.top10Pct?.let { "${"%.1f".format(it)}%" } ?: "—", Modifier.weight(1f))
            MetricTile("GT Score", report.gtScore?.let { "${"%.0f".format(it)}/100" } ?: "—", Modifier.weight(1f))
        }

        // Action Buttons (Alerts + MWA Swap + MWA Audit Stamp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onOpenAlertDialog,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Set Alert", fontSize = 12.sp)
            }
            Button(
                onClick = onOpenSwapDialog,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = SolanaMint, contentColor = ObsidianBg)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Swap (MWA)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = {
                if (state.canTransact && intentSender != null) onStampMemo() else onConnectWallet()
            },
            enabled = !state.isSubmittingTx,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp), tint = SolanaPurple)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (state.canTransact) {
                    "Stamp Audit Memo On-Chain (${state.cluster.label})"
                } else {
                    "Connect MWA Wallet to Sign & Swap"
                },
                fontSize = 12.sp
            )
        }

        state.lastTxSignature?.let { sig ->
            Text(
                text = "Last Tx: ${Formatters.shortAddress(sig)} (Tap to open Solana Explorer)",
                color = SolanaMint,
                fontSize = 12.sp,
                modifier = Modifier.clickable { onOpenExplorerTx(sig) }
            )
        }
    }

    // 24h Sparkline Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("24h Price Action (OHLCV)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        OhlcvSparkline(candles = report.ohlcvPoints)
    }

    // Plain-Language Security Checklist
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("On-Chain Security & Holder Breakdown", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        report.riskFactors.forEach { factor ->
            val iconColor = when (factor.severity) {
                RiskSeverity.GOOD -> RiskSafe
                RiskSeverity.WARN -> RiskCaution
                RiskSeverity.DANGER -> RiskDanger
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = if (factor.severity == RiskSeverity.GOOD) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(factor.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(factor.detail, color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }

    // Top DEX Pools
    if (report.topPools.isNotEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Top Solana DEX Pools", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            report.topPools.take(4).forEach { pool ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceElevated)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pool.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${pool.dexName} • ${Formatters.shortAddress(pool.address)}", color = TextSecondary, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Liq ${Formatters.formatCompactUsd(pool.liquidityUsd)}", color = TextPrimary, fontSize = 12.sp)
                        Text("Vol ${Formatters.formatCompactUsd(pool.volume24hUsd)}", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    CoinGeckoAttributionFooter(
        sourceLabel = "Data provided by CoinGecko (${report.dataSourceLabel})"
    )
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated)
            .padding(10.dp)
    ) {
        Text(label, color = TextSecondary, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun CreateAlertDialog(
    report: TokenSecurityReport,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean, Double?) -> Unit
) {
    val defaultTarget = (report.priceUsd ?: 0.001) * 1.15
    var priceText by remember { mutableStateOf("%.6f".format(defaultTarget)) }
    var triggerAbove by remember { mutableStateOf(true) }
    var liqGuardText by remember { mutableStateOf("10000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Alert for ${report.symbol}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current price: ${Formatters.formatUsdPrice(report.priceUsd)}",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Target Price (USD)") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (triggerAbove) "Trigger when price >= target" else "Trigger when price <= target", fontSize = 13.sp)
                    Switch(checked = triggerAbove, onCheckedChange = { triggerAbove = it })
                }
                OutlinedTextField(
                    value = liqGuardText,
                    onValueChange = { liqGuardText = it },
                    label = { Text("Alert if Liquidity < USD (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = priceText.toDoubleOrNull() ?: return@Button
                val minLiq = liqGuardText.toDoubleOrNull()
                onSave(target, triggerAbove, minLiq)
            }) {
                Text("Save Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun JupiterSwapDialog(
    report: TokenSecurityReport,
    state: MainViewState,
    intentSender: ActivityResultSender?,
    onDismiss: () -> Unit,
    onRefreshQuote: (Double) -> Unit,
    onExecuteSwap: () -> Unit,
    onConnectWallet: () -> Unit
) {
    var solAmountText by remember { mutableStateOf("0.05") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Swap SOL -> ${report.symbol}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (report.safetyVerdict == SafetyVerdict.HIGH_RISK) {
                    Text(
                        "Warning: ${report.symbol} has HIGH RISK signals (${report.riskScore}/100). Verify before signing.",
                        color = RiskDanger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (state.cluster == SolanaCluster.DEVNET) {
                    Text(
                        "Tip: Jupiter quotes route on Mainnet. Switch to Mainnet in Wallet tab for live swaps, or use Audit Memo Stamp on Devnet.",
                        color = RiskCaution,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = solAmountText,
                        onValueChange = { solAmountText = it },
                        label = { Text("SOL Amount") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        solAmountText.toDoubleOrNull()?.let(onRefreshQuote)
                    }) {
                        Text("Quote")
                    }
                }

                if (state.isQuotingSwap) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Fetching Jupiter route...", fontSize = 12.sp, color = TextSecondary)
                    }
                }

                state.swapError?.let {
                    Text(it, color = RiskDanger, fontSize = 12.sp)
                }

                state.swapQuote?.let { q ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevated)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Est. Receive: ${q.outputAmountUi} ${report.symbol}", color = SolanaMint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Route: ${q.routeSummary}", color = TextSecondary, fontSize = 12.sp)
                        Text("Price Impact: ${q.priceImpactPct}", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (!state.canTransact || intentSender == null) {
                Button(onClick = onConnectWallet) { Text("Connect Wallet") }
            } else {
                Button(
                    onClick = onExecuteSwap,
                    enabled = state.swapQuote != null && !state.isSubmittingTx
                ) {
                    Text(if (state.isSubmittingTx) "Signing..." else "Sign & Swap (MWA)")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

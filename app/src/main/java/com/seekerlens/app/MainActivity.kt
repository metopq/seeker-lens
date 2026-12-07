package com.seekerlens.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.seekerlens.app.ui.components.Formatters
import com.seekerlens.app.ui.screens.AlertsScreen
import com.seekerlens.app.ui.screens.ScanScreen
import com.seekerlens.app.ui.screens.TrendingScreen
import com.seekerlens.app.ui.screens.WalletSettingsScreen
import com.seekerlens.app.ui.theme.BorderSubtle
import com.seekerlens.app.ui.theme.ObsidianBg
import com.seekerlens.app.ui.theme.SeekerLensTheme
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.SurfaceDark
import com.seekerlens.app.ui.theme.TextPrimary
import com.seekerlens.app.ui.theme.TextSecondary
import com.seekerlens.app.viewmodel.MainViewModel
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import dagger.hilt.android.AndroidEntryPoint

private enum class SeekerTab(val label: String, val icon: ImageVector) {
    SCAN("Scan", Icons.Default.QrCodeScanner),
    TRENDING("Trending", Icons.Default.LocalFireDepartment),
    ALERTS("Alerts", Icons.Default.Notifications),
    WALLET("Wallet", Icons.Default.AccountBalanceWallet)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingDeepLinkMint by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractDeepLinkMint(intent)
        val sender = ActivityResultSender(this)

        setContent {
            SeekerLensTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = ObsidianBg) {
                    SeekerLensRoot(
                        intentSender = sender,
                        deepLinkMint = pendingDeepLinkMint,
                        onDeepLinkConsumed = { pendingDeepLinkMint = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractDeepLinkMint(intent)
    }

    private fun extractDeepLinkMint(intent: Intent?) {
        val data = intent?.data ?: return
        val mint = data.getQueryParameter("mint")
        if (!mint.isNullOrBlank()) {
            pendingDeepLinkMint = mint
        }
    }
}

@Composable
fun SeekerLensRoot(
    intentSender: ActivityResultSender? = null,
    deepLinkMint: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    viewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.viewState.collectAsState()
    var activeTab by remember { mutableStateOf(SeekerTab.SCAN) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(deepLinkMint) {
        if (!deepLinkMint.isNullOrBlank()) {
            activeTab = SeekerTab.SCAN
            viewModel.scanToken(deepLinkMint, forceRefresh = true)
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceDark)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "SeekerLens",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Solana Token Safety & Swap Guard",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianBg)
                        .border(1.dp, if (state.canTransact) SolanaMint else BorderSubtle, RoundedCornerShape(20.dp))
                        .clickable {
                            if (!state.canTransact && intentSender != null) {
                                viewModel.connectWallet(intentSender)
                            } else {
                                activeTab = SeekerTab.WALLET
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.canTransact) SolanaMint else TextSecondary)
                    )
                    Text(
                        text = if (state.canTransact) Formatters.shortAddress(state.userAddress) else "Connect Wallet",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                SeekerTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeTab) {
                SeekerTab.SCAN -> ScanScreen(
                    state = state,
                    intentSender = intentSender,
                    onMintInputChange = viewModel::onMintInputChanged,
                    onScanMint = { mint -> viewModel.scanToken(mint, forceRefresh = true) },
                    onScanRawInput = viewModel::scanFromRawInput,
                    onCreateAlert = viewModel::addAlert,
                    onRequestQuote = viewModel::requestSwapQuote,
                    onExecuteSwap = {
                        val q = state.swapQuote
                        if (intentSender != null && q != null) {
                            viewModel.executeJupiterSwap(intentSender, q)
                        }
                    },
                    onStampMemo = { report ->
                        if (intentSender != null) viewModel.stampVerificationMemo(intentSender, report)
                    },
                    onConnectWallet = {
                        if (intentSender != null) viewModel.connectWallet(intentSender)
                    }
                )
                SeekerTab.TRENDING -> TrendingScreen(
                    state = state,
                    onRefresh = { viewModel.loadTrendingPools(forceRefresh = true) },
                    onSelectToken = { mint ->
                        activeTab = SeekerTab.SCAN
                        viewModel.scanToken(mint, forceRefresh = true)
                    }
                )
                SeekerTab.ALERTS -> AlertsScreen(
                    state = state,
                    onToggleAlert = viewModel::toggleAlert,
                    onDeleteAlert = viewModel::deleteAlert,
                    onCheckAlertsNow = viewModel::checkAlertsNow,
                    onSelectMint = { mint ->
                        activeTab = SeekerTab.SCAN
                        viewModel.scanToken(mint, forceRefresh = false)
                    }
                )
                SeekerTab.WALLET -> WalletSettingsScreen(
                    state = state,
                    intentSender = intentSender,
                    onConnectWallet = { if (intentSender != null) viewModel.connectWallet(intentSender) },
                    onDisconnectWallet = viewModel::disconnectWallet,
                    onSignTestMessage = { msg -> if (intentSender != null) viewModel.signTestMessage(intentSender, msg) },
                    onRequestAirdrop = viewModel::requestDevnetAirdrop,
                    onSelectCluster = viewModel::setCluster,
                    onSaveApiSettings = viewModel::updateApiSettings
                )
            }
        }
    }
}

package com.seekerlens.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seekerlens.app.model.ApiSourceMode
import com.seekerlens.app.model.SolanaCluster
import com.seekerlens.app.ui.components.CoinGeckoAttributionFooter
import com.seekerlens.app.ui.theme.BorderSubtle
import com.seekerlens.app.ui.theme.ObsidianBg
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.SurfaceDark
import com.seekerlens.app.ui.theme.SurfaceElevated
import com.seekerlens.app.ui.theme.TextPrimary
import com.seekerlens.app.ui.theme.TextSecondary
import com.seekerlens.app.viewmodel.MainViewState
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletSettingsScreen(
    state: MainViewState,
    intentSender: ActivityResultSender?,
    onConnectWallet: () -> Unit,
    onDisconnectWallet: () -> Unit,
    onSignTestMessage: (String) -> Unit,
    onRequestAirdrop: () -> Unit,
    onSelectCluster: (SolanaCluster) -> Unit,
    onSaveApiSettings: (ApiSourceMode, String, String, Boolean) -> Unit
) {
    var selectedMode by remember(state.apiSourceMode) { mutableStateOf(state.apiSourceMode) }
    var proxyUrlText by remember(state.proxyUrl) { mutableStateOf(state.proxyUrl) }
    var runtimeKeyText by remember(state.runtimeApiKey) { mutableStateOf(state.runtimeApiKey) }
    var isProKey by remember(state.isProKey) { mutableStateOf(state.isProKey) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // MWA Wallet Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Solana Mobile Wallet Adapter", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (state.canTransact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(state.userLabel.ifBlank { "Connected Wallet" }, color = SolanaMint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(state.userAddress, color = TextSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("${"%.4f".format(state.solBalance)} SOL (${state.cluster.label})", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSignTestMessage("SeekerLens MWA Verification") },
                        enabled = intentSender != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sign Msg", fontSize = 12.sp)
                    }
                    if (state.cluster == SolanaCluster.DEVNET) {
                        OutlinedButton(
                            onClick = onRequestAirdrop,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("1 SOL Airdrop", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = onDisconnectWallet,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Disconnect", fontSize = 12.sp)
                    }
                }
            } else {
                Text(
                    "Connect Phantom, Solflare, Seed Vault, or FakeWallet via Mobile Wallet Adapter.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Button(
                    onClick = onConnectWallet,
                    enabled = intentSender != null,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SolanaMint, contentColor = ObsidianBg)
                ) {
                    Text("Connect MWA Wallet", fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Cluster:", color = TextSecondary, fontSize = 13.sp)
                SolanaCluster.values().forEach { c ->
                    FilterChip(
                        selected = state.cluster == c,
                        onClick = { onSelectCluster(c) },
                        label = { Text(c.label, fontSize = 12.sp) }
                    )
                }
            }
        }

        // CoinGecko Data Source Security Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("CoinGecko Data Source (Zero Bundled Keys)", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "No CoinGecko API key is bundled in this APK. Choose Keyless GeckoTerminal, your own backend Proxy, or enter a personal runtime key.",
                color = TextSecondary,
                fontSize = 12.sp
            )

            ApiSourceMode.values().forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(mode.description, color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }

            if (selectedMode == ApiSourceMode.PROXY) {
                OutlinedTextField(
                    value = proxyUrlText,
                    onValueChange = { proxyUrlText = it },
                    label = { Text("Proxy Base URL (e.g. http://10.0.2.2:8787)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedMode == ApiSourceMode.BYOK_RUNTIME) {
                OutlinedTextField(
                    value = runtimeKeyText,
                    onValueChange = { runtimeKeyText = it },
                    label = { Text("Runtime CoinGecko Demo/Pro Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use Pro API Host (pro-api.coingecko.com)", color = TextPrimary, fontSize = 12.sp)
                    Switch(checked = isProKey, onCheckedChange = { isProKey = it })
                }
            }

            Button(
                onClick = { onSaveApiSettings(selectedMode, proxyUrlText, runtimeKeyText, isProKey) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Data Source Settings")
            }
        }

        CoinGeckoAttributionFooter()
    }
}

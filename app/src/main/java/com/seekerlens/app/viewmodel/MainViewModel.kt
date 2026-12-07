package com.seekerlens.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.seekerlens.app.BuildConfig
import com.seekerlens.app.alerts.PriceAlertWorker
import com.seekerlens.app.model.ApiSourceMode
import com.seekerlens.app.model.PriceAlertRule
import com.seekerlens.app.model.SolanaCluster
import com.seekerlens.app.model.SwapQuoteSummary
import com.seekerlens.app.model.TokenSecurityReport
import com.seekerlens.app.model.TrendingPoolItem
import com.seekerlens.app.network.CoinGeckoClient
import com.seekerlens.app.network.JupiterSwapClient
import com.seekerlens.app.network.SolanaMintExtractor
import com.seekerlens.app.usecase.AccountBalanceUseCase
import com.seekerlens.app.usecase.ConfirmTransactionUseCase
import com.seekerlens.app.usecase.Connected
import com.seekerlens.app.usecase.MemoTransactionUseCase
import com.seekerlens.app.usecase.PersistenceUseCase
import com.seekerlens.app.usecase.RequestAirdropUseCase
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import com.solana.mobilewalletadapter.clientlib.successPayload
import com.solana.publickey.SolanaPublicKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class MainViewState(
    val mintInput: String = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
    val isScanning: Boolean = false,
    val scanError: String? = null,
    val currentReport: TokenSecurityReport? = null,
    val recentMints: List<String> = emptyList(),

    val isLoadingTrending: Boolean = false,
    val trendingError: String? = null,
    val trendingPools: List<TrendingPoolItem> = emptyList(),

    val alerts: List<PriceAlertRule> = emptyList(),
    val isCheckingAlerts: Boolean = false,

    val isQuotingSwap: Boolean = false,
    val swapQuote: SwapQuoteSummary? = null,
    val swapError: String? = null,
    val isSubmittingTx: Boolean = false,
    val lastTxSignature: String? = null,

    val cluster: SolanaCluster = SolanaCluster.MAINNET,
    val canTransact: Boolean = false,
    val solBalance: Double = 0.0,
    val userAddress: String = "",
    val userLabel: String = "",

    val apiSourceMode: ApiSourceMode = ApiSourceMode.GECKOTERMINAL_PUBLIC,
    val proxyUrl: String = BuildConfig.COINGECKO_PROXY_URL,
    val runtimeApiKey: String = "",
    val isProKey: Boolean = false,

    val snackbarMessage: String? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val walletAdapter: MobileWalletAdapter,
    private val persistenceUseCase: PersistenceUseCase,
    private val coinGeckoClient: CoinGeckoClient,
    private val jupiterSwapClient: JupiterSwapClient
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(MainViewState())
    val viewState: StateFlow<MainViewState> get() = _state

    init {
        loadInitialState()
    }

    private fun currentRpcUri(): Uri = when (_state.value.cluster) {
        SolanaCluster.MAINNET -> BuildConfig.MAINNET_RPC_URI.toUri()
        SolanaCluster.DEVNET -> BuildConfig.RPC_URI.toUri()
    }

    private fun loadInitialState() {
        val cluster = persistenceUseCase.getCluster()
        val mode = persistenceUseCase.getApiSourceMode(BuildConfig.COINGECKO_PROXY_URL)
        val proxyUrl = persistenceUseCase.getProxyUrl(BuildConfig.COINGECKO_PROXY_URL)
        val runtimeKey = persistenceUseCase.getUserRuntimeApiKey()
        val isPro = persistenceUseCase.isProKey()
        val alerts = persistenceUseCase.getAlerts()
        val recent = persistenceUseCase.getRecentMints()
        val conn = persistenceUseCase.getWalletConnection()

        if (conn is Connected) {
            walletAdapter.authToken = conn.authToken
        }

        _state.update {
            it.copy(
                cluster = cluster,
                apiSourceMode = mode,
                proxyUrl = proxyUrl,
                runtimeApiKey = runtimeKey,
                isProKey = isPro,
                alerts = alerts,
                recentMints = recent,
                canTransact = conn is Connected,
                userAddress = (conn as? Connected)?.publicKey?.base58().orEmpty(),
                userLabel = (conn as? Connected)?.accountLabel.orEmpty()
            )
        }

        if (conn is Connected) {
            getBalance(conn.publicKey)
        }
        if (alerts.any { it.isEnabled }) {
            PriceAlertWorker.schedulePeriodicChecks(getApplication())
        }
        scanToken(_state.value.mintInput)
        loadTrendingPools()
    }

    fun onMintInputChanged(value: String) {
        _state.update { it.copy(mintInput = value) }
    }

    fun scanFromRawInput(rawInput: String) {
        val extracted = SolanaMintExtractor.extractMint(rawInput)
        if (extracted == null) {
            _state.update {
                it.copy(snackbarMessage = "Could not find a valid Solana mint address in scanned input.")
            }
            return
        }
        _state.update { it.copy(mintInput = extracted) }
        scanToken(extracted, forceRefresh = true)
    }

    fun scanToken(mint: String = _state.value.mintInput, forceRefresh: Boolean = false) {
        val clean = SolanaMintExtractor.extractMint(mint) ?: mint.trim()
        if (!SolanaMintExtractor.isValidBase58Mint(clean)) {
            _state.update { it.copy(scanError = "Enter a valid Solana token mint address (32-44 Base58 chars).") }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    mintInput = clean,
                    isScanning = true,
                    scanError = null,
                    swapQuote = null,
                    swapError = null
                )
            }
            runCatching {
                coinGeckoClient.scanSolanaToken(clean, forceRefresh)
            }.onSuccess { report ->
                persistenceUseCase.addRecentMint(report.address)
                _state.update {
                    it.copy(
                        isScanning = false,
                        currentReport = report,
                        recentMints = persistenceUseCase.getRecentMints()
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isScanning = false,
                        scanError = err.message ?: "Failed to fetch CoinGecko data."
                    )
                }
            }
        }
    }

    fun loadTrendingPools(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingTrending = true, trendingError = null) }
            runCatching {
                coinGeckoClient.fetchTrendingSolanaPools(forceRefresh)
            }.onSuccess { pools ->
                _state.update {
                    it.copy(
                        isLoadingTrending = false,
                        trendingPools = pools
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingTrending = false,
                        trendingError = err.message ?: "Failed to load trending Solana pools."
                    )
                }
            }
        }
    }

    fun addAlert(
        report: TokenSecurityReport,
        targetPriceUsd: Double,
        triggerAbove: Boolean,
        minLiquidityUsd: Double?
    ) {
        val rule = PriceAlertRule(
            id = UUID.randomUUID().toString(),
            mint = report.address,
            symbol = report.symbol,
            name = report.name,
            targetPriceUsd = targetPriceUsd,
            triggerAbove = triggerAbove,
            minLiquidityUsd = minLiquidityUsd,
            isEnabled = true,
            lastCheckedPriceUsd = report.priceUsd,
            lastCheckedLiquidityUsd = report.totalReserveUsd
        )
        val updated = listOf(rule) + _state.value.alerts
        persistenceUseCase.saveAlerts(updated)
        PriceAlertWorker.schedulePeriodicChecks(getApplication())
        _state.update {
            it.copy(
                alerts = updated,
                snackbarMessage = "Alert set for ${report.symbol}. Background checks enabled."
            )
        }
    }

    fun toggleAlert(id: String) {
        val updated = _state.value.alerts.map {
            if (it.id == id) it.copy(isEnabled = !it.isEnabled) else it
        }
        persistenceUseCase.saveAlerts(updated)
        _state.update { it.copy(alerts = updated) }
    }

    fun deleteAlert(id: String) {
        val updated = _state.value.alerts.filterNot { it.id == id }
        persistenceUseCase.saveAlerts(updated)
        _state.update { it.copy(alerts = updated) }
    }

    fun checkAlertsNow() {
        viewModelScope.launch {
            _state.update { it.copy(isCheckingAlerts = true) }
            val summary = PriceAlertWorker.evaluateAlerts(
                context = getApplication(),
                coinGeckoClient = coinGeckoClient,
                persistenceUseCase = persistenceUseCase
            )
            _state.update {
                it.copy(
                    isCheckingAlerts = false,
                    alerts = summary.updatedAlerts,
                    snackbarMessage = "Checked ${summary.checked} alert(s): ${summary.triggered} triggered."
                )
            }
        }
    }

    fun requestSwapQuote(outputMint: String, outputDecimals: Int, solAmount: Double) {
        viewModelScope.launch {
            _state.update { it.copy(isQuotingSwap = true, swapError = null, swapQuote = null) }
            runCatching {
                jupiterSwapClient.getSolToTokenQuote(
                    outputMint = outputMint,
                    outputDecimals = outputDecimals,
                    inputSolAmount = solAmount
                )
            }.onSuccess { quote ->
                _state.update { it.copy(isQuotingSwap = false, swapQuote = quote) }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isQuotingSwap = false,
                        swapError = err.message ?: "Failed to fetch Jupiter quote."
                    )
                }
            }
        }
    }

    fun executeJupiterSwap(sender: ActivityResultSender, quote: SwapQuoteSummary) {
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingTx = true) }
            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val txBytes = jupiterSwapClient.buildSwapTransactionBytes(
                    quoteJson = quote.rawQuoteJson,
                    userPublicKeyBase58 = account.base58()
                )
                signAndSendTransactions(arrayOf(txBytes))
            }
            handleTxResult(result, successPrefix = "Swap submitted")
        }
    }

    fun stampVerificationMemo(sender: ActivityResultSender, report: TokenSecurityReport) {
        val memoText = "SeekerLens|${report.symbol}|${report.address}|${report.safetyVerdict.name}|Score:${report.riskScore}|Data:CoinGecko"
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingTx = true) }
            val rpc = currentRpcUri()
            val result = walletAdapter.transact(sender) { authResult ->
                val account = SolanaPublicKey(authResult.accounts.first().publicKey)
                val memoTx = MemoTransactionUseCase(rpc, account, memoText)
                signAndSendTransactions(arrayOf(memoTx.serialize()))
            }
            handleTxResult(result, successPrefix = "Audit Memo stamped on Solana")
        }
    }

    private fun handleTxResult(
        result: TransactionResult<MobileWalletAdapterClient.SignAndSendTransactionsResult>,
        successPrefix: String
    ) {
        when (result) {
            is TransactionResult.Success -> {
                val sigBytes = result.successPayload?.signatures?.firstOrNull()
                val sig = sigBytes?.let { Base58.encodeToString(it) }
                _state.update {
                    it.copy(
                        isSubmittingTx = false,
                        lastTxSignature = sig,
                        snackbarMessage = if (sig != null) "$successPrefix: ${sig.take(12)}..." else "Transaction signed."
                    )
                }
                val conn = persistenceUseCase.getWalletConnection()
                if (conn is Connected) getBalance(conn.publicKey)
            }
            is TransactionResult.NoWalletFound -> {
                _state.update {
                    it.copy(
                        isSubmittingTx = false,
                        snackbarMessage = "No MWA-compatible wallet found (install Phantom, Solflare, or FakeWallet)."
                    )
                }
            }
            is TransactionResult.Failure -> {
                _state.update {
                    it.copy(
                        isSubmittingTx = false,
                        snackbarMessage = "Transaction failed: ${result.e.message}"
                    )
                }
            }
        }
    }

    fun connectWallet(sender: ActivityResultSender) {
        viewModelScope.launch {
            when (val result = walletAdapter.connect(sender)) {
                is TransactionResult.Success -> {
                    val conn = Connected(
                        SolanaPublicKey(result.authResult.publicKey),
                        result.authResult.accountLabel ?: "Seeker Wallet",
                        result.authResult.authToken
                    )
                    persistenceUseCase.persistConnection(
                        conn.publicKey,
                        conn.accountLabel,
                        conn.authToken
                    )
                    _state.update {
                        it.copy(
                            canTransact = true,
                            userAddress = conn.publicKey.base58(),
                            userLabel = conn.accountLabel,
                            snackbarMessage = "Connected: ${conn.publicKey.base58().take(6)}...${conn.publicKey.base58().takeLast(4)}"
                        )
                    }
                    getBalance(conn.publicKey)
                }
                is TransactionResult.NoWalletFound -> {
                    _state.update {
                        it.copy(snackbarMessage = "No MWA wallet found on device. Install FakeWallet, Solflare, or Phantom.")
                    }
                }
                is TransactionResult.Failure -> {
                    _state.update {
                        it.copy(snackbarMessage = "Wallet connection failed: ${result.e.message}")
                    }
                }
            }
        }
    }

    fun signTestMessage(sender: ActivityResultSender, message: String) {
        viewModelScope.launch {
            val result = walletAdapter.transact(sender) {
                signMessagesDetached(arrayOf(message.toByteArray()), arrayOf(it.accounts.first().publicKey))
            }
            when (result) {
                is TransactionResult.Success -> {
                    val sig = result.successPayload?.messages?.firstOrNull()?.signatures?.firstOrNull()
                    _state.update {
                        it.copy(
                            snackbarMessage = sig?.let { b -> "Signed message: ${Base58.encodeToString(b).take(14)}..." }
                                ?: "Message signed."
                        )
                    }
                }
                is TransactionResult.NoWalletFound -> {
                    _state.update { it.copy(snackbarMessage = "No MWA wallet found.") }
                }
                is TransactionResult.Failure -> {
                    _state.update { it.copy(snackbarMessage = "Message sign failed: ${result.e.message}") }
                }
            }
        }
    }

    fun disconnectWallet() {
        persistenceUseCase.clearConnection()
        _state.update {
            it.copy(
                canTransact = false,
                solBalance = 0.0,
                userAddress = "",
                userLabel = "",
                snackbarMessage = "Disconnected wallet."
            )
        }
    }

    fun setCluster(cluster: SolanaCluster) {
        persistenceUseCase.setCluster(cluster)
        _state.update { it.copy(cluster = cluster) }
        val conn = persistenceUseCase.getWalletConnection()
        if (conn is Connected) getBalance(conn.publicKey)
    }

    fun requestDevnetAirdrop() {
        val conn = persistenceUseCase.getWalletConnection() as? Connected ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val sig = RequestAirdropUseCase(BuildConfig.RPC_URI.toUri(), conn.publicKey, 1_000_000_000L)
                ConfirmTransactionUseCase(BuildConfig.RPC_URI.toUri(), sig)
            }.onSuccess {
                _state.update { it.copy(snackbarMessage = "1 SOL Devnet airdrop confirmed!") }
                if (_state.value.cluster == SolanaCluster.DEVNET) getBalance(conn.publicKey)
            }.onFailure { err ->
                _state.update { it.copy(snackbarMessage = "Airdrop failed: ${err.message}") }
            }
        }
    }

    fun getBalance(account: SolanaPublicKey) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                AccountBalanceUseCase(currentRpcUri(), account)
            }.onSuccess { lamports ->
                _state.update { it.copy(solBalance = lamports / 1_000_000_000.0) }
            }
        }
    }

    fun updateApiSettings(
        mode: ApiSourceMode,
        proxyUrl: String,
        runtimeKey: String,
        isProKey: Boolean
    ) {
        persistenceUseCase.setApiSourceMode(mode)
        persistenceUseCase.setProxyUrl(proxyUrl)
        persistenceUseCase.setUserRuntimeApiKey(runtimeKey)
        persistenceUseCase.setIsProKey(isProKey)
        _state.update {
            it.copy(
                apiSourceMode = mode,
                proxyUrl = proxyUrl.trim(),
                runtimeApiKey = runtimeKey.trim(),
                isProKey = isProKey,
                snackbarMessage = "Saved CoinGecko data source settings."
            )
        }
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }
}

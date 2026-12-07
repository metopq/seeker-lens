package com.seekerlens.app.model

import kotlinx.serialization.Serializable

enum class SolanaCluster(val label: String, val chainId: String, val explorerQuery: String) {
    MAINNET("Mainnet-Beta", "solana:mainnet", ""),
    DEVNET("Devnet", "solana:devnet", "?cluster=devnet")
}

enum class ApiSourceMode(val label: String, val description: String) {
    GECKOTERMINAL_PUBLIC(
        "GeckoTerminal Public (Keyless)",
        "Direct on-chain Solana API with zero API key in the APK."
    ),
    PROXY(
        "CoinGecko Proxy Server",
        "Routes through your backend proxy where COINGECKO_API_KEY stays off-device."
    ),
    BYOK_RUNTIME(
        "Runtime CoinGecko Key (BYOK)",
        "User-supplied Demo/Pro API key stored locally on device, never bundled in APK."
    )
}

enum class SafetyVerdict(val title: String, val subtitle: String) {
    SAFE("LOW RISK", "Core on-chain safety checks look healthy."),
    CAUTION("CAUTION", "Review highlighted concentration or liquidity notes before swapping."),
    HIGH_RISK("HIGH RISK", "Critical risk signals detected. Verify carefully before signing.")
}

enum class RiskSeverity { GOOD, WARN, DANGER }

data class RiskFactor(
    val label: String,
    val detail: String,
    val severity: RiskSeverity
)

data class GtScoreBreakdown(
    val pool: Double? = null,
    val transaction: Double? = null,
    val creation: Double? = null,
    val info: Double? = null,
    val holders: Double? = null
)

data class PoolSummary(
    val address: String,
    val name: String,
    val dexName: String,
    val liquidityUsd: Double?,
    val volume24hUsd: Double?,
    val priceChange24hPct: Double?,
    val createdAt: String?
)

data class OhlcvCandle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

data class TokenSecurityReport(
    val address: String,
    val name: String,
    val symbol: String,
    val decimals: Int,
    val imageUrl: String?,
    val coingeckoCoinId: String?,
    val description: String?,
    val websites: List<String>,
    val twitterHandle: String?,
    val priceUsd: Double?,
    val priceChange24hPct: Double?,
    val volume24hUsd: Double?,
    val totalReserveUsd: Double?,
    val marketCapUsd: Double?,
    val fdvUsd: Double?,
    val gtScore: Double?,
    val gtScoreDetails: GtScoreBreakdown?,
    val gtVerified: Boolean,
    val mintAuthorityEnabled: Boolean?,
    val freezeAuthorityEnabled: Boolean?,
    val isHoneypot: String,
    val devAddress: String?,
    val devHoldingPct: Double?,
    val holderCount: Long?,
    val top10Pct: Double?,
    val top11To20Pct: Double?,
    val top21To40Pct: Double?,
    val restPct: Double?,
    val topPools: List<PoolSummary>,
    val ohlcvPoints: List<OhlcvCandle>,
    val safetyVerdict: SafetyVerdict,
    val riskScore: Int,
    val riskFactors: List<RiskFactor>,
    val dataSourceLabel: String,
    val fetchedAtMillis: Long
)

data class TrendingPoolItem(
    val poolAddress: String,
    val poolName: String,
    val baseTokenAddress: String,
    val baseTokenSymbol: String,
    val baseTokenName: String,
    val baseTokenImageUrl: String?,
    val dexName: String,
    val priceUsd: Double?,
    val priceChange24hPct: Double?,
    val volume24hUsd: Double?,
    val reserveUsd: Double?,
    val createdAt: String?
)

@Serializable
data class PriceAlertRule(
    val id: String,
    val mint: String,
    val symbol: String,
    val name: String,
    val targetPriceUsd: Double,
    val triggerAbove: Boolean,
    val minLiquidityUsd: Double? = null,
    val isEnabled: Boolean = true,
    val lastCheckedPriceUsd: Double? = null,
    val lastCheckedLiquidityUsd: Double? = null,
    val triggeredAtMillis: Long? = null
)

data class SwapQuoteSummary(
    val inputMint: String,
    val outputMint: String,
    val inputAmountSol: Double,
    val outputAmountUi: String,
    val priceImpactPct: String,
    val routeSummary: String,
    val rawQuoteJson: String
)

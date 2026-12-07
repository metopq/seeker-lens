package com.seekerlens.app.network

import com.seekerlens.app.model.RiskFactor
import com.seekerlens.app.model.RiskSeverity
import com.seekerlens.app.model.SafetyVerdict

object SafetyAnalyzer {
    data class AnalysisResult(
        val verdict: SafetyVerdict,
        val safetyScore: Int,
        val factors: List<RiskFactor>
    )

    fun evaluate(
        mintAuthorityEnabled: Boolean?,
        freezeAuthorityEnabled: Boolean?,
        isHoneypot: String,
        top10Pct: Double?,
        devHoldingPct: Double?,
        totalReserveUsd: Double?,
        gtScore: Double?,
        holderCount: Long?
    ): AnalysisResult {
        val factors = mutableListOf<RiskFactor>()
        var score = 100
        var hardDanger = false

        when (mintAuthorityEnabled) {
            false -> factors += RiskFactor(
                "Mint Authority Revoked",
                "Supply is fixed; issuer cannot mint extra tokens.",
                RiskSeverity.GOOD
            )
            true -> {
                score -= 30
                hardDanger = true
                factors += RiskFactor(
                    "Active Mint Authority",
                    "Issuer can mint unlimited additional supply.",
                    RiskSeverity.DANGER
                )
            }
            null -> {
                score -= 5
                factors += RiskFactor(
                    "Mint Authority Unverified",
                    "Mint authority metadata was not reported for this asset.",
                    RiskSeverity.WARN
                )
            }
        }

        when (freezeAuthorityEnabled) {
            false -> factors += RiskFactor(
                "Freeze Authority Revoked",
                "Token accounts cannot be frozen by the deployer.",
                RiskSeverity.GOOD
            )
            true -> {
                score -= 25
                hardDanger = true
                factors += RiskFactor(
                    "Active Freeze Authority",
                    "Deployer can freeze holder token accounts.",
                    RiskSeverity.DANGER
                )
            }
            null -> {
                score -= 5
                factors += RiskFactor(
                    "Freeze Authority Unverified",
                    "Freeze authority status was not reported.",
                    RiskSeverity.WARN
                )
            }
        }

        if (isHoneypot.equals("yes", ignoreCase = true) || isHoneypot.equals("true", ignoreCase = true)) {
            score -= 45
            hardDanger = true
            factors += RiskFactor(
                "Honeypot Flag Triggered",
                "CoinGecko/GeckoTerminal security check flagged sell restrictions.",
                RiskSeverity.DANGER
            )
        }

        if (totalReserveUsd != null) {
            when {
                totalReserveUsd >= 100_000.0 -> factors += RiskFactor(
                    "Healthy DEX Liquidity",
                    "Pool reserves exceed \$100K, lowering slippage risk.",
                    RiskSeverity.GOOD
                )
                totalReserveUsd >= 15_000.0 -> {
                    score -= 10
                    factors += RiskFactor(
                        "Moderate Pool Liquidity",
                        "Reserves under \$100K; watch price impact on larger swaps.",
                        RiskSeverity.WARN
                    )
                }
                else -> {
                    score -= 25
                    factors += RiskFactor(
                        "Thin DEX Liquidity",
                        "Reserves below \$15K; high slippage and volatility risk.",
                        RiskSeverity.DANGER
                    )
                }
            }
        }

        if (top10Pct != null) {
            when {
                top10Pct <= 25.0 -> factors += RiskFactor(
                    "Well-Distributed Holders",
                    "Top 10 wallets hold ${"%.1f".format(top10Pct)}% of supply.",
                    RiskSeverity.GOOD
                )
                top10Pct <= 50.0 -> {
                    score -= 12
                    factors += RiskFactor(
                        "Moderate Holder Concentration",
                        "Top 10 wallets hold ${"%.1f".format(top10Pct)}% of supply.",
                        RiskSeverity.WARN
                    )
                }
                else -> {
                    score -= 25
                    hardDanger = true
                    factors += RiskFactor(
                        "High Whale Concentration",
                        "Top 10 wallets control ${"%.1f".format(top10Pct)}% of supply.",
                        RiskSeverity.DANGER
                    )
                }
            }
        }

        if (devHoldingPct != null && devHoldingPct > 5.0) {
            score -= if (devHoldingPct > 15.0) 20 else 10
            factors += RiskFactor(
                "Developer Wallet Exposure",
                "Deployer wallet holds ${"%.1f".format(devHoldingPct)}% of supply.",
                if (devHoldingPct > 15.0) RiskSeverity.DANGER else RiskSeverity.WARN
            )
        }

        if (gtScore != null) {
            when {
                gtScore >= 70.0 -> factors += RiskFactor(
                    "Strong GT Score (${"%.0f".format(gtScore)}/100)",
                    "Pool activity, metadata, and holder profile score strongly.",
                    RiskSeverity.GOOD
                )
                gtScore >= 45.0 -> {
                    score -= 8
                    factors += RiskFactor(
                        "Mid GT Score (${"%.0f".format(gtScore)}/100)",
                        "Mixed pool/info signals; verify token social & liquidity depth.",
                        RiskSeverity.WARN
                    )
                }
                else -> {
                    score -= 18
                    factors += RiskFactor(
                        "Low GT Score (${"%.0f".format(gtScore)}/100)",
                        "Early-stage or low-confidence on-chain profile.",
                        RiskSeverity.DANGER
                    )
                }
            }
        }

        if (holderCount != null && holderCount < 250) {
            score -= 8
            factors += RiskFactor(
                "Early Holder Base ($holderCount holders)",
                "Very small holder count indicates early or illiquid market.",
                RiskSeverity.WARN
            )
        }

        val clampedScore = score.coerceIn(5, 100)
        val verdict = when {
            hardDanger || clampedScore < 55 -> SafetyVerdict.HIGH_RISK
            clampedScore < 80 -> SafetyVerdict.CAUTION
            else -> SafetyVerdict.SAFE
        }
        return AnalysisResult(verdict, clampedScore, factors)
    }
}

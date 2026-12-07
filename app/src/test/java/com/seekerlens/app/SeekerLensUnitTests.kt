package com.seekerlens.app

import com.seekerlens.app.model.SafetyVerdict
import com.seekerlens.app.network.SafetyAnalyzer
import com.seekerlens.app.network.SolanaMintExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeekerLensUnitTests {

    @Test
    fun extractMint_handlesRawMintAndUrls() {
        val bonk = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
        assertEquals(bonk, SolanaMintExtractor.extractMint(bonk))
        assertEquals(bonk, SolanaMintExtractor.extractMint("solana:SomeRecipient?spl-token=$bonk"))
        assertEquals(bonk, SolanaMintExtractor.extractMint("https://jup.ag/swap/SOL-$bonk"))
        assertEquals(bonk, SolanaMintExtractor.extractMint("seekerlens://scan?mint=$bonk"))
        assertNull(SolanaMintExtractor.extractMint("not-a-mint"))
    }

    @Test
    fun safetyAnalyzer_flagsActiveMintAndThinLiquidity() {
        val risky = SafetyAnalyzer.evaluate(
            mintAuthorityEnabled = true,
            freezeAuthorityEnabled = true,
            isHoneypot = "no",
            top10Pct = 65.0,
            devHoldingPct = 20.0,
            totalReserveUsd = 4000.0,
            gtScore = 30.0,
            holderCount = 50L
        )
        assertEquals(SafetyVerdict.HIGH_RISK, risky.verdict)

        val safe = SafetyAnalyzer.evaluate(
            mintAuthorityEnabled = false,
            freezeAuthorityEnabled = false,
            isHoneypot = "no",
            top10Pct = 18.0,
            devHoldingPct = 1.0,
            totalReserveUsd = 500_000.0,
            gtScore = 88.0,
            holderCount = 25_000L
        )
        assertEquals(SafetyVerdict.SAFE, safe.verdict)
    }
}

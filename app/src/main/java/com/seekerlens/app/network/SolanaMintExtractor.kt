package com.seekerlens.app.network

import android.net.Uri

object SolanaMintExtractor {
    private val base58CandidateRegex = Regex("[1-9A-HJ-NP-Za-km-z]{32,44}")
    private const val SOL_WRAPPED_MINT = "So11111111111111111111111111111111111111112"

    /**
     * Extracts a Solana token mint address from raw text, a Solana Pay URI,
     * a SeekerLens deep link, or popular DEX/explorer URLs.
     */
    fun extractMint(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Check query parameters first (e.g. solana:...?spl-token=MINT or seekerlens://scan?mint=MINT)
        runCatching {
            val uri = Uri.parse(trimmed)
            uri.getQueryParameter("mint")?.takeIf(::isValidBase58Mint)?.let { return it }
            uri.getQueryParameter("spl-token")?.takeIf(::isValidBase58Mint)?.let { return it }
            uri.getQueryParameter("token")?.takeIf(::isValidBase58Mint)?.let { return it }
            uri.getQueryParameter("outputMint")?.takeIf(::isValidBase58Mint)?.let { return it }
        }

        // Jupiter swap URLs look like .../swap/SOL-<MINT>
        if (trimmed.contains("jup.ag", ignoreCase = true) && trimmed.contains("-")) {
            val afterDash = trimmed.substringAfterLast("-").substringBefore("?")
            if (isValidBase58Mint(afterDash)) return afterDash
        }

        // Find all Base58 candidates and prefer non-WSOL mint if multiple appear
        val candidates = base58CandidateRegex.findAll(trimmed).map { it.value }.toList()
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it != SOL_WRAPPED_MINT } ?: candidates.first()
    }

    fun isValidBase58Mint(value: String): Boolean {
        return value.length in 32..44 && base58CandidateRegex.matches(value)
    }
}

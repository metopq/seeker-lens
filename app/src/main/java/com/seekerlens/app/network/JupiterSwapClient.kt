package com.seekerlens.app.network

import android.util.Base64
import com.seekerlens.app.model.SwapQuoteSummary
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JupiterSwapClient @Inject constructor(
    private val httpClient: HttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val WSOL_MINT = "So11111111111111111111111111111111111111112"
        private const val QUOTE_BASE = "https://lite-api.jup.ag/swap/v1/quote"
        private const val SWAP_URL = "https://lite-api.jup.ag/swap/v1/swap"
    }

    suspend fun getSolToTokenQuote(
        outputMint: String,
        outputDecimals: Int,
        inputSolAmount: Double,
        slippageBps: Int = 100
    ): SwapQuoteSummary = withContext(Dispatchers.IO) {
        val lamports = (inputSolAmount * 1_000_000_000.0).toLong().coerceAtLeast(100_000L)
        val url = "$QUOTE_BASE?inputMint=$WSOL_MINT&outputMint=$outputMint&amount=$lamports&slippageBps=$slippageBps"
        val response = httpClient.get(url) {
            header("Accept", "application/json")
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Jupiter quote failed (${response.status.value}): ${body.take(120)}")
        }
        val root = json.parseToJsonElement(body).jsonObject
        val outRaw = (root["outAmount"] as? JsonPrimitive)?.content
            ?: throw IllegalStateException("Jupiter quote returned no outAmount.")
        val impactRaw = (root["priceImpactPct"] as? JsonPrimitive)?.content ?: "0"
        val routeLabels = root["routePlan"]?.jsonArray?.mapNotNull { step ->
            step.jsonObject["swapInfo"]?.jsonObject?.get("label")?.jsonPrimitive?.content
        }?.distinct()?.joinToString(" -> ").orEmpty().ifBlank { "Jupiter Best Route" }

        val outUi = runCatching {
            BigDecimal(outRaw)
                .divide(BigDecimal.TEN.pow(outputDecimals.coerceIn(0, 12)), 6, RoundingMode.DOWN)
                .stripTrailingZeros()
                .toPlainString()
        }.getOrDefault(outRaw)

        val impactFormatted = runCatching {
            val pct = impactRaw.toDouble() * 100.0
            "${"%.3f".format(pct)}%"
        }.getOrDefault(impactRaw)

        SwapQuoteSummary(
            inputMint = WSOL_MINT,
            outputMint = outputMint,
            inputAmountSol = inputSolAmount,
            outputAmountUi = outUi,
            priceImpactPct = impactFormatted,
            routeSummary = routeLabels,
            rawQuoteJson = body
        )
    }

    suspend fun buildSwapTransactionBytes(
        quoteJson: String,
        userPublicKeyBase58: String
    ): ByteArray = withContext(Dispatchers.IO) {
        val quoteElement = json.parseToJsonElement(quoteJson)
        val payload = buildJsonObject {
            put("quoteResponse", quoteElement)
            put("userPublicKey", userPublicKeyBase58)
            put("wrapAndUnwrapSol", true)
            put("dynamicComputeUnitLimit", true)
        }
        val response = httpClient.post(SWAP_URL) {
            contentType(ContentType.Application.Json)
            setBody(payload.toString())
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw IllegalStateException("Jupiter swap build failed (${response.status.value}): ${body.take(140)}")
        }
        val root = json.parseToJsonElement(body).jsonObject
        val txBase64 = (root["swapTransaction"] as? JsonPrimitive)?.content
            ?: throw IllegalStateException("Jupiter swap response missing swapTransaction.")
        Base64.decode(txBase64, Base64.DEFAULT)
    }
}

package com.seekerlens.app.network

import com.seekerlens.app.BuildConfig
import com.seekerlens.app.model.ApiSourceMode
import com.seekerlens.app.model.GtScoreBreakdown
import com.seekerlens.app.model.OhlcvCandle
import com.seekerlens.app.model.PoolSummary
import com.seekerlens.app.model.TokenSecurityReport
import com.seekerlens.app.model.TrendingPoolItem
import com.seekerlens.app.usecase.PersistenceUseCase
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CoinGeckoClient @Inject constructor(
    private val httpClient: HttpClient,
    private val persistenceUseCase: PersistenceUseCase
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val reportCache = ConcurrentHashMap<String, Pair<Long, TokenSecurityReport>>()
    private var trendingCache: Pair<Long, List<TrendingPoolItem>>? = null

    private data class EndpointConfig(
        val baseUrl: String,
        val headerName: String?,
        val headerValue: String?,
        val sourceLabel: String
    )

    private fun resolveEndpointConfig(): EndpointConfig {
        val mode = persistenceUseCase.getApiSourceMode(BuildConfig.COINGECKO_PROXY_URL)
        val proxyUrl = persistenceUseCase.getProxyUrl(BuildConfig.COINGECKO_PROXY_URL).trimEnd('/')
        val runtimeKey = persistenceUseCase.getUserRuntimeApiKey()
        val isPro = persistenceUseCase.isProKey()

        return when {
            mode == ApiSourceMode.PROXY && proxyUrl.isNotBlank() -> EndpointConfig(
                baseUrl = "$proxyUrl/onchain",
                headerName = null,
                headerValue = null,
                sourceLabel = "CoinGecko API via Proxy"
            )
            mode == ApiSourceMode.BYOK_RUNTIME && runtimeKey.isNotBlank() -> {
                if (isPro) {
                    EndpointConfig(
                        baseUrl = "https://pro-api.coingecko.com/api/v3/onchain",
                        headerName = "x-cg-pro-api-key",
                        headerValue = runtimeKey,
                        sourceLabel = "CoinGecko Pro API (Runtime Key)"
                    )
                } else {
                    EndpointConfig(
                        baseUrl = "https://api.coingecko.com/api/v3/onchain",
                        headerName = "x-cg-demo-api-key",
                        headerValue = runtimeKey,
                        sourceLabel = "CoinGecko Demo API (Runtime Key)"
                    )
                }
            }
            else -> EndpointConfig(
                baseUrl = "https://api.geckoterminal.com/api/v2",
                headerName = "Accept",
                headerValue = "application/json;version=20230302",
                sourceLabel = "GeckoTerminal / CoinGecko Onchain API"
            )
        }
    }

    private suspend fun getJson(path: String): Pair<JsonObject, String> = withContext(Dispatchers.IO) {
        val cfg = resolveEndpointConfig()
        val url = "${cfg.baseUrl}$path"
        val response: HttpResponse = httpClient.get(url) {
            if (cfg.headerName != null && cfg.headerValue != null) {
                header(cfg.headerName, cfg.headerValue)
            }
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            val friendly = when (response.status.value) {
                404 -> "Solana token or pool not indexed on CoinGecko/GeckoTerminal yet."
                429 -> "Rate limit reached. Wait a moment or configure a CoinGecko Proxy URL in Settings."
                401, 403 -> "API authentication rejected (${response.status.value}). Check Settings."
                else -> "CoinGecko API error (${response.status.value}): ${body.take(140)}"
            }
            throw CoinGeckoApiException(friendly)
        }
        json.parseToJsonElement(body).jsonObject to cfg.sourceLabel
    }

    suspend fun scanSolanaToken(mint: String, forceRefresh: Boolean = false): TokenSecurityReport {
        val cleanMint = mint.trim()
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            reportCache[cleanMint]?.let { (cachedAt, report) ->
                if (now - cachedAt < 45_000L) return report
            }
        }

        return coroutineScope {
            val tokenDeferred = async {
                getJson("/networks/solana/tokens/$cleanMint?include=top_pools")
            }
            val infoDeferred = async {
                runCatching { getJson("/networks/solana/tokens/$cleanMint/info") }.getOrNull()
            }

            val (tokenRoot, sourceLabel) = tokenDeferred.await()
            val infoRoot = infoDeferred.await()?.first

            val tokenData = tokenRoot["data"]?.jsonObject ?: throw CoinGeckoApiException("Missing token payload.")
            val tokenAttrs = tokenData["attributes"]?.jsonObject ?: JsonObject(emptyMap())
            val infoAttrs = infoRoot?.get("data")?.jsonObject?.get("attributes")?.jsonObject ?: JsonObject(emptyMap())

            val includedPools = tokenRoot["included"]?.jsonArray?.mapNotNull { el ->
                val obj = el.jsonObject
                if (obj.str("type") != "pool") return@mapNotNull null
                val pAttrs = obj["attributes"]?.jsonObject ?: return@mapNotNull null
                val dexId = obj["relationships"]?.jsonObject
                    ?.get("dex")?.jsonObject
                    ?.get("data")?.jsonObject
                    ?.str("id") ?: "DEX"
                PoolSummary(
                    address = pAttrs.str("address") ?: obj.str("id")?.removePrefix("solana_").orEmpty(),
                    name = pAttrs.str("name") ?: "Pool",
                    dexName = formatDexName(dexId),
                    liquidityUsd = pAttrs.dbl("reserve_in_usd")
                        ?: ((pAttrs.dbl("base_token_liquidity_usd") ?: 0.0) + (pAttrs.dbl("quote_token_liquidity_usd") ?: 0.0)).takeIf { it > 0.0 },
                    volume24hUsd = pAttrs["volume_usd"]?.jsonObject?.dbl("h24"),
                    priceChange24hPct = pAttrs["price_change_percentage"]?.jsonObject?.dbl("h24"),
                    createdAt = pAttrs.str("pool_created_at")
                )
            }.orEmpty()

            val topPoolAddress = includedPools.firstOrNull()?.address
            val ohlcvRoot = if (!topPoolAddress.isNullOrBlank()) {
                runCatching {
                    getJson("/networks/solana/pools/$topPoolAddress/ohlcv/hour?aggregate=1&limit=24")
                }.getOrNull()?.first
            } else {
                null
            }

            val candles = parseOhlcv(ohlcvRoot)
            val priceUsd = tokenAttrs.dbl("price_usd")
                ?: candles.lastOrNull()?.close
            val priceChange24h = includedPools.firstOrNull()?.priceChange24hPct
                ?: computeOhlcvDeltaPct(candles)

            val gtScore = infoAttrs.dbl("gt_score")
            val gtDetailsObj = infoAttrs["gt_score_details"]?.jsonObject
            val gtScoreDetails = gtDetailsObj?.let {
                GtScoreBreakdown(
                    pool = it.dbl("pool"),
                    transaction = it.dbl("transaction"),
                    creation = it.dbl("creation"),
                    info = it.dbl("info"),
                    holders = it.dbl("holders")
                )
            }

            val holdersObj = infoAttrs["holders"]?.jsonObject
            val distObj = holdersObj?.get("distribution_percentage")?.jsonObject
            val top10Pct = distObj?.dbl("top_10")
            val top11To20Pct = distObj?.dbl("11_20")
            val top21To40Pct = distObj?.dbl("21_40")
            val restPct = distObj?.dbl("rest")
            val holderCount = holdersObj?.lng("count")

            val mintAuthority = parseAuthorityFlag(infoAttrs.str("mint_authority"))
            val freezeAuthority = parseAuthorityFlag(infoAttrs.str("freeze_authority"))
            val isHoneypot = infoAttrs.str("is_honeypot") ?: "unknown"
            val devHoldingPct = infoAttrs.dbl("developer_holding_percentage")
            val totalReserveUsd = tokenAttrs.dbl("total_reserve_in_usd")
                ?: includedPools.firstOrNull()?.liquidityUsd

            val safety = SafetyAnalyzer.evaluate(
                mintAuthorityEnabled = mintAuthority,
                freezeAuthorityEnabled = freezeAuthority,
                isHoneypot = isHoneypot,
                top10Pct = top10Pct,
                devHoldingPct = devHoldingPct,
                totalReserveUsd = totalReserveUsd,
                gtScore = gtScore,
                holderCount = holderCount
            )

            val report = TokenSecurityReport(
                address = tokenAttrs.str("address") ?: cleanMint,
                name = infoAttrs.str("name") ?: tokenAttrs.str("name") ?: "Unknown Token",
                symbol = (infoAttrs.str("symbol") ?: tokenAttrs.str("symbol") ?: "TOKEN").uppercase(),
                decimals = infoAttrs.int("decimals") ?: tokenAttrs.int("decimals") ?: 6,
                imageUrl = infoAttrs.str("image_url") ?: tokenAttrs.str("image_url"),
                coingeckoCoinId = infoAttrs.str("coingecko_coin_id") ?: tokenAttrs.str("coingecko_coin_id"),
                description = infoAttrs.str("description"),
                websites = infoAttrs["websites"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNullCompat() }.orEmpty(),
                twitterHandle = infoAttrs.str("twitter_handle"),
                priceUsd = priceUsd,
                priceChange24hPct = priceChange24h,
                volume24hUsd = tokenAttrs["volume_usd"]?.jsonObject?.dbl("h24"),
                totalReserveUsd = totalReserveUsd,
                marketCapUsd = tokenAttrs.dbl("market_cap_usd"),
                fdvUsd = tokenAttrs.dbl("fdv_usd"),
                gtScore = gtScore,
                gtScoreDetails = gtScoreDetails,
                gtVerified = infoAttrs.bool("gt_verified") ?: false,
                mintAuthorityEnabled = mintAuthority,
                freezeAuthorityEnabled = freezeAuthority,
                isHoneypot = isHoneypot,
                devAddress = infoAttrs.str("developer_address"),
                devHoldingPct = devHoldingPct,
                holderCount = holderCount,
                top10Pct = top10Pct,
                top11To20Pct = top11To20Pct,
                top21To40Pct = top21To40Pct,
                restPct = restPct,
                topPools = includedPools,
                ohlcvPoints = candles,
                safetyVerdict = safety.verdict,
                riskScore = safety.safetyScore,
                riskFactors = safety.factors,
                dataSourceLabel = sourceLabel,
                fetchedAtMillis = now
            )

            reportCache[cleanMint] = now to report
            report
        }
    }

    suspend fun fetchTrendingSolanaPools(forceRefresh: Boolean = false): List<TrendingPoolItem> {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            trendingCache?.let { (cachedAt, list) ->
                if (now - cachedAt < 60_000L) return list
            }
        }

        val (root, _) = getJson("/networks/solana/trending_pools?include=base_token,dex&page=1")
        val includedMap = root["included"]?.jsonArray?.associateBy {
            "${it.jsonObject.str("type")}:${it.jsonObject.str("id")}"
        }.orEmpty()

        val pools = root["data"]?.jsonArray?.mapNotNull { el ->
            val obj = el.jsonObject
            val attrs = obj["attributes"]?.jsonObject ?: return@mapNotNull null
            val rels = obj["relationships"]?.jsonObject

            val baseTokenId = rels?.get("base_token")?.jsonObject?.get("data")?.jsonObject?.str("id").orEmpty()
            val dexId = rels?.get("dex")?.jsonObject?.get("data")?.jsonObject?.str("id") ?: "solana"

            val baseTokenAttrs = includedMap["token:$baseTokenId"]?.jsonObject?.get("attributes")?.jsonObject
            val dexAttrs = includedMap["dex:$dexId"]?.jsonObject?.get("attributes")?.jsonObject

            val baseAddress = baseTokenAttrs?.str("address") ?: baseTokenId.removePrefix("solana_")
            if (baseAddress.isBlank()) return@mapNotNull null

            val poolName = attrs.str("name") ?: "SOL Pool"
            val fallbackSymbol = poolName.substringBefore("/").trim().ifBlank { "TOKEN" }

            TrendingPoolItem(
                poolAddress = attrs.str("address") ?: obj.str("id")?.removePrefix("solana_").orEmpty(),
                poolName = poolName,
                baseTokenAddress = baseAddress,
                baseTokenSymbol = (baseTokenAttrs?.str("symbol") ?: fallbackSymbol).uppercase(),
                baseTokenName = baseTokenAttrs?.str("name") ?: fallbackSymbol,
                baseTokenImageUrl = baseTokenAttrs?.str("image_url"),
                dexName = dexAttrs?.str("name") ?: formatDexName(dexId),
                priceUsd = attrs.dbl("base_token_price_usd"),
                priceChange24hPct = attrs["price_change_percentage"]?.jsonObject?.dbl("h24"),
                volume24hUsd = attrs["volume_usd"]?.jsonObject?.dbl("h24"),
                reserveUsd = attrs.dbl("reserve_in_usd"),
                createdAt = attrs.str("pool_created_at")
            )
        }.orEmpty()

        trendingCache = now to pools
        return pools
    }

    private fun parseOhlcv(root: JsonObject?): List<OhlcvCandle> {
        val list = root?.get("data")?.jsonObject
            ?.get("attributes")?.jsonObject
            ?.get("ohlcv_list")?.jsonArray ?: return emptyList()

        return list.mapNotNull { row ->
            val arr = row as? JsonArray ?: return@mapNotNull null
            if (arr.size < 6) return@mapNotNull null
            val ts = arr[0].jsonPrimitive.longOrNull ?: return@mapNotNull null
            val open = arr[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val high = arr[2].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val low = arr[3].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val close = arr[4].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
            val vol = arr[5].jsonPrimitive.doubleOrNull ?: 0.0
            OhlcvCandle(ts, open, high, low, close, vol)
        }.sortedBy { it.timestampSec }
    }

    private fun computeOhlcvDeltaPct(candles: List<OhlcvCandle>): Double? {
        if (candles.size < 2) return null
        val first = candles.first().open
        val last = candles.last().close
        if (first <= 0.0) return null
        return ((last - first) / first) * 100.0
    }

    private fun parseAuthorityFlag(raw: String?): Boolean? = when (raw?.lowercase()) {
        "yes", "true", "enabled" -> true
        "no", "false", "revoked", "disabled" -> false
        else -> null
    }

    private fun formatDexName(raw: String): String =
        raw.replace("_", " ").replace("-", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNullCompat()?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.dbl(key: String): Double? =
        (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNullCompat()?.toDoubleOrNull() }

    private fun JsonObject.lng(key: String): Long? =
        (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.contentOrNullCompat()?.toLongOrNull() }

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNullCompat()?.toIntOrNull() }

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonPrimitive.contentOrNullCompat(): String? =
        if (this.isString) this.content else this.content.takeIf { it != "null" }

    class CoinGeckoApiException(message: String) : RuntimeException(message)
}

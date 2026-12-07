package com.seekerlens.app.usecase

import android.content.SharedPreferences
import com.seekerlens.app.model.ApiSourceMode
import com.seekerlens.app.model.PriceAlertRule
import com.seekerlens.app.model.SolanaCluster
import com.solana.publickey.SolanaPublicKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

sealed class WalletConnection

object NotConnected : WalletConnection()

data class Connected(
    val publicKey: SolanaPublicKey,
    val accountLabel: String,
    val authToken: String
) : WalletConnection()

@Singleton
class PersistenceUseCase @Inject constructor(
    private val sharedPreferences: SharedPreferences
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var connection: WalletConnection = NotConnected

    fun getWalletConnection(): WalletConnection {
        return when (connection) {
            is Connected -> connection
            is NotConnected -> {
                val key = sharedPreferences.getString(PUBKEY_KEY, "")
                val accountLabel = sharedPreferences.getString(ACCOUNT_LABEL, "") ?: ""
                val token = sharedPreferences.getString(AUTH_TOKEN_KEY, "")

                if (key.isNullOrEmpty() || token.isNullOrEmpty()) {
                    NotConnected
                } else {
                    Connected(SolanaPublicKey.from(key), accountLabel, token).also {
                        connection = it
                    }
                }
            }
        }
    }

    fun persistConnection(pubKey: SolanaPublicKey, accountLabel: String, token: String) {
        sharedPreferences.edit().apply {
            putString(PUBKEY_KEY, pubKey.base58())
            putString(ACCOUNT_LABEL, accountLabel)
            putString(AUTH_TOKEN_KEY, token)
        }.apply()

        connection = Connected(pubKey, accountLabel, token)
    }

    fun clearConnection() {
        sharedPreferences.edit().apply {
            putString(PUBKEY_KEY, "")
            putString(ACCOUNT_LABEL, "")
            putString(AUTH_TOKEN_KEY, "")
        }.apply()

        connection = NotConnected
    }

    fun getCluster(): SolanaCluster {
        val raw = sharedPreferences.getString(CLUSTER_KEY, SolanaCluster.MAINNET.name)
        return runCatching { SolanaCluster.valueOf(raw ?: "") }.getOrDefault(SolanaCluster.MAINNET)
    }

    fun setCluster(cluster: SolanaCluster) {
        sharedPreferences.edit().putString(CLUSTER_KEY, cluster.name).apply()
    }

    fun getApiSourceMode(defaultProxyUrl: String): ApiSourceMode {
        val fallback = if (defaultProxyUrl.isNotBlank()) ApiSourceMode.PROXY else ApiSourceMode.GECKOTERMINAL_PUBLIC
        val raw = sharedPreferences.getString(API_MODE_KEY, fallback.name)
        return runCatching { ApiSourceMode.valueOf(raw ?: "") }.getOrDefault(fallback)
    }

    fun setApiSourceMode(mode: ApiSourceMode) {
        sharedPreferences.edit().putString(API_MODE_KEY, mode.name).apply()
    }

    fun getProxyUrl(defaultProxyUrl: String): String {
        return sharedPreferences.getString(PROXY_URL_KEY, defaultProxyUrl)?.trim().orEmpty()
    }

    fun setProxyUrl(url: String) {
        sharedPreferences.edit().putString(PROXY_URL_KEY, url.trim()).apply()
    }

    fun getUserRuntimeApiKey(): String {
        return sharedPreferences.getString(USER_API_KEY, "")?.trim().orEmpty()
    }

    fun setUserRuntimeApiKey(key: String) {
        sharedPreferences.edit().putString(USER_API_KEY, key.trim()).apply()
    }

    fun isProKey(): Boolean = sharedPreferences.getBoolean(IS_PRO_KEY, false)

    fun setIsProKey(isPro: Boolean) {
        sharedPreferences.edit().putBoolean(IS_PRO_KEY, isPro).apply()
    }

    fun getAlerts(): List<PriceAlertRule> {
        val raw = sharedPreferences.getString(ALERTS_KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<PriceAlertRule>>(raw) }.getOrDefault(emptyList())
    }

    fun saveAlerts(alerts: List<PriceAlertRule>) {
        sharedPreferences.edit().putString(ALERTS_KEY, json.encodeToString(alerts)).apply()
    }

    fun getRecentMints(): List<String> {
        val raw = sharedPreferences.getString(RECENT_MINTS_KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun addRecentMint(mint: String) {
        val updated = (listOf(mint) + getRecentMints().filterNot { it == mint }).take(8)
        sharedPreferences.edit().putString(RECENT_MINTS_KEY, json.encodeToString(updated)).apply()
    }

    companion object {
        const val PUBKEY_KEY = "stored_pubkey"
        const val ACCOUNT_LABEL = "stored_account_label"
        const val AUTH_TOKEN_KEY = "stored_auth_token"
        const val CLUSTER_KEY = "solana_cluster"
        const val API_MODE_KEY = "coingecko_api_mode"
        const val PROXY_URL_KEY = "coingecko_proxy_url"
        const val USER_API_KEY = "coingecko_runtime_key"
        const val IS_PRO_KEY = "coingecko_is_pro_key"
        const val ALERTS_KEY = "price_alerts_json"
        const val RECENT_MINTS_KEY = "recent_mints_json"
    }
}

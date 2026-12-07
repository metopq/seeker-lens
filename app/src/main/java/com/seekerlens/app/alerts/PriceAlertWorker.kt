package com.seekerlens.app.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.seekerlens.app.model.PriceAlertRule
import com.seekerlens.app.network.CoinGeckoClient
import com.seekerlens.app.usecase.PersistenceUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

class PriceAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerDependencies {
        fun coinGeckoClient(): CoinGeckoClient
        fun persistenceUseCase(): PersistenceUseCase
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerDependencies::class.java
        )
        val result = evaluateAlerts(
            context = applicationContext,
            coinGeckoClient = entryPoint.coinGeckoClient(),
            persistenceUseCase = entryPoint.persistenceUseCase()
        )
        return if (result.errors > 0 && result.checked == 0) Result.retry() else Result.success()
    }

    data class AlertCheckSummary(
        val checked: Int,
        val triggered: Int,
        val errors: Int,
        val updatedAlerts: List<PriceAlertRule>
    )

    companion object {
        private const val UNIQUE_WORK_NAME = "seeker_lens_price_alert_poll"

        fun schedulePeriodicChecks(context: Context) {
            val request = PeriodicWorkRequestBuilder<PriceAlertWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        suspend fun evaluateAlerts(
            context: Context,
            coinGeckoClient: CoinGeckoClient,
            persistenceUseCase: PersistenceUseCase
        ): AlertCheckSummary {
            val existing = persistenceUseCase.getAlerts()
            if (existing.isEmpty()) return AlertCheckSummary(0, 0, 0, emptyList())

            var checked = 0
            var triggered = 0
            var errors = 0
            val now = System.currentTimeMillis()

            val updated = existing.map { rule ->
                if (!rule.isEnabled) return@map rule
                runCatching {
                    val report = coinGeckoClient.scanSolanaToken(rule.mint, forceRefresh = true)
                    checked++
                    val currentPrice = report.priceUsd
                    val currentLiq = report.totalReserveUsd

                    val priceHit = currentPrice != null && (
                        (rule.triggerAbove && currentPrice >= rule.targetPriceUsd) ||
                            (!rule.triggerAbove && currentPrice <= rule.targetPriceUsd)
                        )
                    val liqHit = rule.minLiquidityUsd != null &&
                        currentLiq != null &&
                        currentLiq < rule.minLiquidityUsd

                    if (priceHit || liqHit) {
                        triggered++
                        val reason = buildString {
                            if (priceHit && currentPrice != null) {
                                val dir = if (rule.triggerAbove) "reached >= " else "dropped <= "
                                append("${rule.symbol} $dir\$${formatPrice(rule.targetPriceUsd)} (now \$${formatPrice(currentPrice)}).")
                            }
                            if (liqHit && currentLiq != null) {
                                if (isNotEmpty()) append(" ")
                                append("Pool liquidity fell to \$${"%,.0f".format(currentLiq)}.")
                            }
                            append(" Tap to scan & swap.")
                        }
                        AlertNotificationHelper.showAlertNotification(
                            context = context,
                            notificationId = rule.id.hashCode(),
                            title = "SeekerLens Alert: ${rule.symbol}",
                            body = reason,
                            mint = rule.mint
                        )
                        rule.copy(
                            lastCheckedPriceUsd = currentPrice,
                            lastCheckedLiquidityUsd = currentLiq,
                            triggeredAtMillis = now
                        )
                    } else {
                        rule.copy(
                            lastCheckedPriceUsd = currentPrice,
                            lastCheckedLiquidityUsd = currentLiq
                        )
                    }
                }.getOrElse {
                    errors++
                    rule
                }
            }

            persistenceUseCase.saveAlerts(updated)
            return AlertCheckSummary(checked, triggered, errors, updated)
        }

        private fun formatPrice(price: Double): String = when {
            price >= 1.0 -> "%.4f".format(price)
            price >= 0.0001 -> "%.6f".format(price)
            else -> "%.8f".format(price)
        }
    }
}

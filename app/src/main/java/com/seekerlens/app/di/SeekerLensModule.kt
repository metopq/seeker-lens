package com.seekerlens.app.di

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import javax.inject.Singleton

private val seekerLensUri = Uri.parse("https://seekerlens.app")
private val seekerLensIconUri = Uri.parse("favicon.ico")
private const val IDENTITY_NAME = "SeekerLens"

@InstallIn(SingletonComponent::class)
@Module
object SeekerLensModule {

    @Provides
    @Singleton
    fun providesSharedPrefs(@ApplicationContext ctx: Context): SharedPreferences {
        return ctx.getSharedPreferences("seeker_lens_prefs", Context.MODE_PRIVATE)
    }

    @Provides
    fun providesMobileWalletAdapter(): MobileWalletAdapter {
        return MobileWalletAdapter(
            connectionIdentity = ConnectionIdentity(
                identityUri = seekerLensUri,
                iconUri = seekerLensIconUri,
                identityName = IDENTITY_NAME
            )
        )
    }

    @Provides
    @Singleton
    fun providesHttpClient(): HttpClient {
        return HttpClient(Android) {
            engine {
                connectTimeout = 15_000
                socketTimeout = 20_000
            }
        }
    }
}

package com.seekerlens.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seekerlens.app.model.TrendingPoolItem
import com.seekerlens.app.ui.components.CoinGeckoAttributionFooter
import com.seekerlens.app.ui.components.Formatters
import com.seekerlens.app.ui.theme.BorderSubtle
import com.seekerlens.app.ui.theme.RiskDanger
import com.seekerlens.app.ui.theme.RiskSafe
import com.seekerlens.app.ui.theme.SolanaMint
import com.seekerlens.app.ui.theme.SolanaPurple
import com.seekerlens.app.ui.theme.SurfaceDark
import com.seekerlens.app.ui.theme.SurfaceElevated
import com.seekerlens.app.ui.theme.TextPrimary
import com.seekerlens.app.ui.theme.TextSecondary
import com.seekerlens.app.viewmodel.MainViewState

@Composable
fun TrendingScreen(
    state: MainViewState,
    onRefresh: () -> Unit,
    onSelectToken: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Trending Solana Pools", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Tap any pool to run a CoinGecko safety scan", color = TextSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh trending", tint = SolanaMint)
            }
        }

        if (state.isLoadingTrending && state.trendingPools.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SolanaMint)
            }
        } else if (state.trendingError != null && state.trendingPools.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(state.trendingError, color = RiskDanger, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.trendingPools, key = { it.poolAddress }) { item ->
                    TrendingPoolCard(item = item, onClick = { onSelectToken(item.baseTokenAddress) })
                }
            }
        }

        CoinGeckoAttributionFooter(
            sourceLabel = "Trending Solana pools provided by CoinGecko / GeckoTerminal"
        )
    }
}

@Composable
private fun TrendingPoolCard(item: TrendingPoolItem, onClick: () -> Unit) {
    val delta = item.priceChange24hPct
    val deltaColor = if ((delta ?: 0.0) >= 0.0) RiskSafe else RiskDanger

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceDark)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!item.baseTokenImageUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.baseTokenImageUrl,
                contentDescription = item.baseTokenSymbol,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(SurfaceElevated)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(SolanaPurple.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(item.baseTokenSymbol.take(3), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.poolName,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${item.dexName} • Liq ${Formatters.formatCompactUsd(item.reserveUsd)} • Vol ${Formatters.formatCompactUsd(item.volume24hUsd)}",
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(Formatters.formatUsdPrice(item.priceUsd), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(Formatters.formatPct(delta), color = deltaColor, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

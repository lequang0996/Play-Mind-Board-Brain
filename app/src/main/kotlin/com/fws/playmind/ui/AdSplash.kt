package com.fws.playmind.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fws.playmind.R

/**
 * Màn chờ lúc mở app từ đầu, phủ lên trang chủ trong khi đợi quảng cáo mở app (tối đa vài giây, xem AdsManager.splashWaiting).
 * Chặn chạm để người dùng không bấm nhầm vào trang chủ phía dưới.
 */
@Composable
fun AdSplash() {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxSize().background(pm.bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(
                painterResource(R.drawable.logo_badge), null,
                Modifier.size(96.dp).clip(shape).border(1.dp, pm.goldBright.copy(alpha = .8f), shape),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(16.dp))
            Text("Play Mind", style = MaterialTheme.typography.headlineMedium, color = pm.ink)
            Text("Board & Brain", style = MaterialTheme.typography.labelMedium, color = pm.gold)
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(Modifier.size(28.dp), color = pm.gold, strokeWidth = 3.dp)
        }
    }
}

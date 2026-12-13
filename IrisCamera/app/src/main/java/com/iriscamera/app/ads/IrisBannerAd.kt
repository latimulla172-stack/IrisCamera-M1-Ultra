package com.iriscamera.app.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

@Composable
fun IrisBannerAd(canRequestAds: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val adView = remember { AdView(context) }
    val widthDp = (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt().coerceAtMost(400)
    val adSize = remember(widthDp) { AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp) }

    LaunchedEffect(canRequestAds, adSize) {
        if (canRequestAds) {
            adView.loadAd(
                BannerAdRequest.Builder(IrisAdsController.BANNER_TEST_UNIT_ID, adSize).build(),
                object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) = Unit
                    override fun onAdFailedToLoad(adError: LoadAdError) = Unit
                }
            )
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }

    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xEE171717)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("SPONSORED", color = Color(0xFFC7A568), fontSize = 8.sp, letterSpacing = 1.5.sp)
        AndroidView(
            modifier = Modifier.wrapContentWidth().heightIn(min = 50.dp, max = 110.dp),
            factory = { adView }
        )
    }
}

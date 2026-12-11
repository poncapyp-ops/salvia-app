package com.salvia.app;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.yandex.mobileads.common.AdError;
import com.yandex.mobileads.common.AdRequestConfiguration;
import com.yandex.mobileads.common.AdRequestError;
import com.yandex.mobileads.common.ImpressionData;
import com.yandex.mobileads.common.MobileAds;
import com.yandex.mobileads.rewarded.Reward;
import com.yandex.mobileads.rewarded.RewardedAd;
import com.yandex.mobileads.rewarded.RewardedAdEventListener;
import com.yandex.mobileads.rewarded.RewardedAdLoadListener;
import com.yandex.mobileads.rewarded.RewardedAdLoader;

public class MainActivity extends AppCompatActivity {

    private static final String AD_UNIT_ID = "R-M-20627951-1";

    private WebView webView;
    private RewardedAdLoader rewardedAdLoader;
    @Nullable private RewardedAd rewardedAd;
    private boolean rewardedFlag = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new AdBridge(), "YandexAds");
        webView.loadUrl("file:///android_asset/index.html");

        MobileAds.initialize(this, () -> { });

        rewardedAdLoader = new RewardedAdLoader(this);
        rewardedAdLoader.setAdLoadListener(new RewardedAdLoadListener() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewardedAd = ad;
            }
            @Override
            public void onAdFailedToLoad(@NonNull AdRequestError error) {
                rewardedAd = null;
            }
        });
        loadRewardedAd();
    }

    private void loadRewardedAd() {
        AdRequestConfiguration cfg = new AdRequestConfiguration.Builder(AD_UNIT_ID).build();
        rewardedAdLoader.loadAd(cfg);
    }

    private void jsResult(boolean ok) {
        webView.evaluateJavascript("if(window.__onAdResult)window.__onAdResult(" + ok + ")", null);
    }

    private class AdBridge {
        @JavascriptInterface
        public void showRewardedAd() {
            runOnUiThread(() -> {
                if (rewardedAd == null) {
                    jsResult(false);
                    return;
                }
                rewardedFlag = false;
                rewardedAd.setAdEventListener(new RewardedAdEventListener() {
                    @Override public void onAdShown() { }
                    @Override public void onAdClicked() { }
                    @Override public void onAdImpression(@Nullable ImpressionData data) { }
                    @Override public void onRewarded(@NonNull Reward reward) {
                        rewardedFlag = true;
                        jsResult(true);
                    }
                    @Override public void onAdFailedToShow(@NonNull AdError error) {
                        jsResult(false);
                        cleanupAd();
                        loadRewardedAd();
                    }
                    @Override public void onAdDismissed() {
                        if (!rewardedFlag) jsResult(false);
                        cleanupAd();
                        loadRewardedAd();
                    }
                });
                rewardedAd.show(MainActivity.this);
            });
        }
    }

    private void cleanupAd() {
        if (rewardedAd != null) {
            rewardedAd.setAdEventListener(null);
            rewardedAd = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (rewardedAdLoader != null) {
            rewardedAdLoader.setAdLoadListener(null);
            rewardedAdLoader = null;
        }
        cleanupAd();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}

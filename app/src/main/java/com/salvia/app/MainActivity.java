package com.salvia.app;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.ImpressionData;
import com.yandex.mobile.ads.common.MobileAds;
import com.yandex.mobile.ads.rewarded.Reward;
import com.yandex.mobile.ads.rewarded.RewardedAd;
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private RewardedAd rewardedAd;

    // ⚠️ СНАЧАЛА ТЕСТОВЫЙ ID — после проверки замени на R-M-20627951-1
    private static final String AD_UNIT_ID = "R-M-20627951-1";
    // private static final String AD_UNIT_ID = "R-M-20627951-1";

    private static final String TAG = "SalviaAds";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        configureWebView();

        // Регистрируем JS-мост "YandexAds" — его вызывает HTML
        webView.addJavascriptInterface(new AdsBridge(), "YandexAds");

        // Загружаем HTML из папки assets
        webView.loadUrl("file:///android_asset/index.html");

        // Инициализируем SDK Яндекса
        MobileAds.initialize(this, this::loadAd);
    }

    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());
    }

    private void loadAd() {
        rewardedAd = new RewardedAd(this);
        rewardedAd.setAdUnitId(AD_UNIT_ID);

        rewardedAd.setRewardedAdLoadListener(new RewardedAdLoadListener() {
            @Override
            public void onAdLoaded() {
                Log.d(TAG, "Реклама загружена и готова к показу");
            }

            @Override
            public void onAdFailedToLoad(AdRequestError error) {
                Log.e(TAG, "Ошибка загрузки: " + error.getDescription());
                new Handler(Looper.getMainLooper())
                        .postDelayed(MainActivity.this::loadAd, 5000);
            }
        });

        rewardedAd.loadAd();
    }

    private void jsResult(boolean ok) {
        webView.evaluateJavascript(
                "if(window.__onAdResult) window.__onAdResult(" + ok + ");",
                null
        );
    }

    public class AdsBridge {

        @JavascriptInterface
        public void showRewardedAd() {
            runOnUiThread(() -> {
                if (rewardedAd == null || !rewardedAd.isLoaded()) {
                    Log.w(TAG, "Реклама ещё не загружена");
                    jsResult(false);
                    loadAd();
                    return;
                }

                rewardedAd.setRewardedAdEventListener(new RewardedAdEventListener() {
                    @Override
                    public void onRewarded(Reward reward) {
                        Log.d(TAG, "Награда получена: "
                                + reward.getAmount() + " " + reward.getType());
                        jsResult(true);
                    }

                    @Override
                    public void onAdFailedToShow(com.yandex.mobile.ads.common.AdError error) {
                        Log.e(TAG, "Ошибка показа: " + error.getDescription());
                        jsResult(false);
                    }

                    @Override
                    public void onAdDismissed() {
                        Log.d(TAG, "Реклама закрыта — загружаем следующую");
                        loadAd();
                    }

                    @Override public void onAdShown() {}
                    @Override public void onAdClicked() {}
                    @Override public void onAdImpression(ImpressionData d) {}
                });

                rewardedAd.show();
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
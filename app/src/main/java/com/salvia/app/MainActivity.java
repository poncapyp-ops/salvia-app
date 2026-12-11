package com.salvia.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public class MainActivity extends AppCompatActivity {

    private static final String AD_UNIT_ID = "R-M-20627951-1";
    private static final String[] PKGS = {"com.yandex.mobileads", "com.yandex.mobile.ads"};

    private WebView webView;
    private Object loader;
    private Object loadedAd;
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

        initAds();
    }

    private Class<?> cls(String suffix) throws ClassNotFoundException {
        ClassNotFoundException last = null;
        for (String p : PKGS) {
            try { return Class.forName(p + "." + suffix); }
            catch (ClassNotFoundException e) { last = e; }
        }
        throw last;
    }

    private static Object call(Object target, String name, Object... args) throws Exception {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterTypes().length == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }

    private Object proxy(Class<?> iface, final boolean isLoad) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface},
            new InvocationHandler() {
                @Override
                public Object invoke(Object p, Method m, Object[] a) {
                    String n = m.getName();
                    if (isLoad) {
                        if (n.equals("onAdLoaded") && a != null && a.length > 0) loadedAd = a[0];
                        else if (n.equals("onAdFailedToLoad")) loadedAd = null;
                    } else {
                        if (n.equals("onRewarded")) { rewardedFlag = true; jsResult(true); }
                        else if (n.equals("onAdDismissed")) {
                            if (!rewardedFlag) jsResult(false);
                            clearAd(); loadRewardedAd();
                        }
                        else if (n.equals("onAdFailedToShow")) { jsResult(false); clearAd(); loadRewardedAd(); }
                    }
                    return null;
                }
            });
    }

    private void initAds() {
        try {
            Class<?> loaderCls = cls("rewarded.RewardedAdLoader");
            loader = loaderCls.getConstructor(Context.class).newInstance(this);
            Class<?> loadListener = cls("rewarded.RewardedAdLoadListener");
            call(loader, "setAdLoadListener", proxy(loadListener, true));
            loadRewardedAd();
        } catch (Throwable t) {
            loader = null;
        }
    }

    private void loadRewardedAd() {
        if (loader == null) return;
        try {
            Class<?> builderCls = cls("common.AdRequestConfiguration$Builder");
            Object builder = builderCls.getConstructor(String.class).newInstance(AD_UNIT_ID);
            Object cfg = call(builder, "build");
            call(loader, "loadAd", cfg);
        } catch (Throwable ignored) { }
    }

    private void clearAd() {
        if (loadedAd != null) {
            try { call(loadedAd, "setAdEventListener", new Object[]{null}); } catch (Throwable ignored) { }
            loadedAd = null;
        }
    }

    private void jsResult(boolean ok) {
        webView.evaluateJavascript("if(window.__onAdResult)window.__onAdResult(" + ok + ")", null);
    }

    private void showAd() {
        if (loadedAd == null) { jsResult(false); return; }
        try {
            Class<?> evCls = cls("rewarded.RewardedAdEventListener");
            rewardedFlag = false;
            call(loadedAd, "setAdEventListener", proxy(evCls, false));
            call(loadedAd, "show", this);
        } catch (Throwable t) {
            jsResult(false);
        }
    }

    private class AdBridge {
        @JavascriptInterface
        public void showRewardedAd() {
            runOnUiThread(new Runnable() {
                @Override public void run() { showAd(); }
            });
        }
    }

    @Override
    protected void onDestroy() {
        if (loader != null) {
            try { call(loader, "setAdLoadListener", new Object[]{null}); } catch (Throwable ignored) { }
            loader = null;
        }
        clearAd();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}

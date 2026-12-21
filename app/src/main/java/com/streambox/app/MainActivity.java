package com.streambox.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.initialization.InitializationStatus;
import com.google.android.gms.ads.initialization.OnInitializationCompleteListener;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

public class MainActivity extends Activity {
    // IDs REAIS da conta AdMob do StreamBox.
    private static final String REAL_BANNER_ID = "ca-app-pub-3261183041498111/9277138371";
    private static final String REAL_INTER_ID = "ca-app-pub-3261183041498111/6531555538";
    // IDs de TESTE do Google (seguros para testar no seu próprio celular).
    private static final String TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111";
    private static final String TEST_INTER_ID = "ca-app-pub-3940256099942544/1033173712";
    // true = anúncios de TESTE. Só mude para false quando a conta AdMob estiver aprovada
    // e você for distribuir o app. Nunca toque nos seus próprios anúncios reais.
    private static final boolean USE_TEST_ADS = true;
    private static final String BANNER_ID = USE_TEST_ADS ? TEST_BANNER_ID : REAL_BANNER_ID;
    private static final String INTER_ID = USE_TEST_ADS ? TEST_INTER_ID : REAL_INTER_ID;
    private static final String MODO = USE_TEST_ADS ? "[TESTE] " : "[REAL] ";

    // Avisos de diagnóstico dos anúncios na tela. Coloque false quando tudo estiver certo.
    private static final boolean DEBUG_ADS = true;
    private String adMsg = "";
    private boolean adFree = false;
    private final Handler hd = new Handler(Looper.getMainLooper());
    private int bannerTry = 0, interTry = 0;

    private WebView web;
    private AdView adView;
    private InterstitialAd inter;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private boolean fsMode = false;

    private void immersive(boolean on) {
        getWindow().getDecorView().setSystemUiVisibility(on
                ? (View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private void adMsg(String m) { adMsg = m; }

    private void adClosedJs() {
        web.evaluateJavascript("window.adClosed&&window.adClosed()", null);
    }

    private void loadBanner() {
        if (adView != null && !adFree) adView.loadAd(new AdRequest.Builder().build());
    }

    private void loadInter() {
        InterstitialAd.load(this, INTER_ID, new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(InterstitialAd ad) {
                        inter = ad; interTry = 0; adMsg(MODO + "Tela cheia carregou");
                    }

                    @Override
                    public void onAdFailedToLoad(LoadAdError e) {
                        inter = null;
                        adMsg(MODO + "Tela cheia falhou: " + e.getCode() + " " + e.getMessage());
                        if (interTry++ < 5) {
                            hd.postDelayed(new Runnable() { public void run() { loadInter(); } }, 45000);
                        }
                    }
                });
    }

    public class Bridge {
        @JavascriptInterface
        public void fullscreen(final boolean on) {
            runOnUiThread(new Runnable() {
                public void run() {
                    fsMode = on;
                    setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    immersive(on);
                    adView.setVisibility((on || adFree) ? View.GONE : View.VISIBLE);
                }
            });
        }

        @JavascriptInterface
        public void setAdFree(final boolean f) {
            runOnUiThread(new Runnable() {
                public void run() {
                    adFree = f;
                    adView.setVisibility((f || fsMode) ? View.GONE : View.VISIBLE);
                }
            });
        }

        @JavascriptInterface
        public void share(final String text) {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(i, "Compartilhar"));
                }
            });
        }

        @JavascriptInterface
        public String adStatus() {
            if (!DEBUG_ADS) return "";
            return adFree ? "Anúncios desligados (conta sem anúncios)" : adMsg;
        }

        @JavascriptInterface
        public void showAd() {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (adFree) { adClosedJs(); return; }
                    if (inter == null) { loadInter(); adClosedJs(); return; }
                    inter.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override
                        public void onAdDismissedFullScreenContent() {
                            inter = null; loadInter(); adClosedJs();
                        }

                        @Override
                        public void onAdFailedToShowFullScreenContent(AdError e) {
                            inter = null; loadInter(); adClosedJs();
                        }
                    });
                    inter.show(MainActivity.this);
                }
            });
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        MobileAds.initialize(this, new OnInitializationCompleteListener() {
            @Override
            public void onInitializationComplete(InitializationStatus s) { }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF090E22);

        web = new WebView(this);
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        adView = new AdView(this);
        adView.setAdSize(AdSize.BANNER);
        adView.setAdUnitId(BANNER_ID);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(adView, lp);
        setContentView(root);

        adView.setAdListener(new AdListener() {
            @Override
            public void onAdLoaded() { bannerTry = 0; adMsg(MODO + "Banner carregou"); }

            @Override
            public void onAdFailedToLoad(LoadAdError e) {
                adMsg(MODO + "Banner falhou: " + e.getCode() + " " + e.getMessage());
                if (bannerTry++ < 5) {
                    hd.postDelayed(new Runnable() { public void run() { loadBanner(); } }, 45000);
                }
            }
        });
        loadBanner();
        loadInter();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        web.addJavascriptInterface(new Bridge(), "Android");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    return true;
                }
                return false;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = view;
                customCb = cb;
                ((FrameLayout) getWindow().getDecorView()).addView(view,
                        new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT));
                immersive(true);
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                ((FrameLayout) getWindow().getDecorView()).removeView(customView);
                customView = null;
                immersive(false);
                if (customCb != null) customCb.onCustomViewHidden();
            }
        });

        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onPause() { adView.pause(); super.onPause(); }

    @Override
    protected void onResume() { super.onResume(); adView.resume(); }

    @Override
    protected void onDestroy() { hd.removeCallbacksAndMessages(null); adView.destroy(); super.onDestroy(); }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            web.getWebChromeClient().onHideCustomView();
        } else if (fsMode) {
            web.evaluateJavascript("window.exitFs&&window.exitFs()", null);
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}

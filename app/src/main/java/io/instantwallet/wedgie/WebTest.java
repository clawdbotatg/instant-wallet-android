package io.instantwallet.wedgie;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

/** Test only: do passkeys work in the app's own web view? */
public class WebTest extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView.setWebContentsDebuggingEnabled(true);
        WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        boolean auth = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION);
        Log.i("WedgieTest", "web auth feature " + auth);
        if (auth) WebSettingsCompat.setWebAuthenticationSupport(s, WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP);
        w.setWebViewClient(new WebViewClient());
        setContentView(w);
        w.loadUrl("https://instantwallet.io/");
    }
}

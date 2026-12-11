package com.shaban.debtplan;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String PREFS = "app";
    private static final String SERVER_KEY = "server";
    private static final String START_URL = "file:///android_asset/www/index.html";

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        WebSettings st = web.getSettings();
        st.setJavaScriptEnabled(true);
        st.setDomStorageEnabled(true);
        st.setAllowFileAccess(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "AndroidBackup");
        setContentView(web);
        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START_URL);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private String serverUrl() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getString(SERVER_KEY, "");
    }

    private class Bridge {

        @JavascriptInterface
        public String getServer() {
            return serverUrl();
        }

        @JavascriptInterface
        public void setServer(String url) {
            String v = url == null ? "" : url.trim().replaceAll("/+$", "");
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(SERVER_KEY, v).apply();
        }

        @JavascriptInterface
        public String push(String json) {
            return http("POST", json);
        }

        @JavascriptInterface
        public String pull() {
            return http("GET", null);
        }

        private String http(String method, String body) {
            String base = serverUrl();
            if (base.isEmpty()) {
                return body != null ? "ERR: no server" : "";
            }
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(base + "/debt26.json").openConnection();
                c.setRequestMethod(method);
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                if (body != null) {
                    byte[] data = body.getBytes(StandardCharsets.UTF_8);
                    c.setDoOutput(true);
                    c.setFixedLengthStreamingMode(data.length);
                    OutputStream os = c.getOutputStream();
                    os.write(data);
                    os.close();
                }
                int code = c.getResponseCode();
                if (code >= 400) {
                    return body != null ? "ERR: HTTP " + code : "";
                }
                InputStream in = c.getInputStream();
                if (in == null) {
                    return body != null ? "ERR: empty response" : "";
                }
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line);
                }
                r.close();
                return sb.toString();
            } catch (Exception e) {
                return body != null ? "ERR: " + e.getMessage() : "";
            } finally {
                if (c != null) c.disconnect();
            }
        }
    }
}

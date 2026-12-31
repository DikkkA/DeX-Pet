package com.dexpet;

import android.content.Context;
import android.graphics.Color;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/** Menampilkan karakter VRM 3D lewat WebView transparan. */
public class PetView extends WebView {
    public enum Pose { SIT, WALK, DRAG, FALL, SLEEP, PAT, WAVE, DANCE }

    public static final int W = 160, H = 230, SEAT_Y = 170, FEET_Y = 214;

    public Pose pose = Pose.SIT;
    public int direction = 1;

    private String sent = "";

    public PetView(Context context) {
        super(context);
        setBackgroundColor(Color.TRANSPARENT);
        getSettings().setJavaScriptEnabled(true);
        setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!"pet.local".equals(request.getUrl().getHost())) return null;
                try {
                    if ("/model.vrm".equals(request.getUrl().getPath())) {
                        return new WebResourceResponse("model/gltf-binary", null,
                                new FileInputStream(new File(context.getFilesDir(), "model.vrm")));
                    }
                    return new WebResourceResponse("text/html", "utf-8",
                            context.getAssets().open("pet.html"));
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, null);
                }
            }
        });
        loadUrl("https://pet.local/pet.html");
    }

    public void say(String text) {
        evaluateJavascript("say('" + text.replace("'", "\\'") + "')", null);
    }

    public void look(float side) {
        evaluateJavascript("look(" + side + ")", null);
    }

    public void sync() {
        String js = "setState('" + pose.name().toLowerCase(java.util.Locale.ROOT) + "'," + direction + ")";
        // dikirim ulang tiap frame sampai halaman siap menerima
        if (js.equals(sent)) return;
        evaluateJavascript("typeof setState==='function'&&(" + js + ",true)", result -> {
            if ("true".equals(result)) sent = js;
        });
    }
}

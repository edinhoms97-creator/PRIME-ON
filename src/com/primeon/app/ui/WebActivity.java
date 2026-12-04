package com.primeon.app.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * The HTML view of PRIME ON: the reference page (web/prime-on.html) full screen.
 * <p>
 * The page is one self-contained file bundled in the APK (assets/web), so it opens without
 * the network; only the sample videos of its player need the internet. The WebView sits in
 * the same centered 16:9 box as the native screens, so the page always gets a 16:9 viewport
 * and lays itself out between 1280x720 and 1920x1080 (see tools/build_web.py).
 * <p>
 * Keys: the remote goes straight to the page (arrows, OK / Enter, Tab). The Back key is the
 * page's Esc: it closes the player, the dialog or the menu, goes back to Home from an inner
 * screen and, when there is nothing left to close, leaves this screen. The media keys of
 * the remote become the shortcuts of the page's player.
 */
public class WebActivity extends Activity {

    private static final String PAGE = "file:///android_asset/web/prime-on.html";
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** True while the page has something that a Back press closes. */
    private static final String CAN_GO_BACK =
            "(function(){try{return !!(document.querySelector('#modal.on,.menuwrap.open,#player.on')"
                    + "||document.body.dataset.view!=='home'"
                    + "||(document.activeElement&&document.activeElement.tagName==='INPUT'))}"
                    + "catch(e){return false}})()";

    private FrameLayout root;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private boolean messageShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        setContentView(AspectLayout.wrap(this, root));
        Ui.immersive(getWindow());

        try {
            web = new WebView(this);
        } catch (Throwable error) {
            showMessage("Este aparelho não tem WebView: a interface HTML não pode ser aberta.");
            return;
        }

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);              // Watch List, histórico e progresso
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);                // honors <meta name="viewport">
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setTextZoom(100);
        settings.setAllowFileAccess(false);               // only the bundled asset is read
        settings.setAllowContentAccess(false);
        settings.setGeolocationEnabled(false);
        settings.setSavePassword(false);

        web.setBackgroundColor(Ui.BG);
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setHapticFeedbackEnabled(false);
        web.setLongClickable(false);                      // no text selection menu on long press
        web.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                return true;
            }
        });
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                // the page never navigates: anything that is not the bundled page is refused
                return !PAGE.equals(url);
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description,
                                        String failingUrl) {
                if (PAGE.equals(failingUrl)) {
                    failed();
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request != null && request.isForMainFrame()
                        && PAGE.equals(request.getUrl().toString())) {
                    failed();
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                showCustomView(view, callback);
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }

            @Override
            public Bitmap getDefaultVideoPoster() {
                return null;
            }
        });

        root.addView(web, new FrameLayout.LayoutParams(MATCH, MATCH));
        web.requestFocus();
        web.loadUrl(PAGE);
    }

    // ------------------------------------------------------------------ full screen video

    private void showCustomView(View view, WebChromeClient.CustomViewCallback callback) {
        if (customCallback != null) {
            try {
                customCallback.onCustomViewHidden();
            } catch (Throwable ignored) {
                // the page already left full screen
            }
        }
        customCallback = callback;
        if (view == null) {
            // element full screen (the player itself): the WebView keeps drawing the page
            return;
        }
        customView = view;
        root.addView(view, new FrameLayout.LayoutParams(MATCH, MATCH));
        if (web != null) {
            web.setVisibility(View.GONE);
        }
        Ui.immersive(getWindow());
    }

    private void hideCustomView() {
        if (customView != null) {
            root.removeView(customView);
            customView = null;
            if (web != null) {
                web.setVisibility(View.VISIBLE);
            }
        }
        if (customCallback != null) {
            WebChromeClient.CustomViewCallback callback = customCallback;
            customCallback = null;
            try {
                callback.onCustomViewHidden();
            } catch (Throwable ignored) {
                // already hidden
            }
        }
        Ui.immersive(getWindow());
    }

    // ------------------------------------------------------------------ keys

    /** Sends a key to the page exactly as its own keydown handler expects it. */
    private void sendKey(String key) {
        if (web == null) {
            return;
        }
        web.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'" + key
                + "',bubbles:true,cancelable:true}))", null);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (web != null && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            String key = null;
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_MEDIA_PLAY:
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    key = " ";
                    break;
                case KeyEvent.KEYCODE_MEDIA_NEXT:
                    key = "n";
                    break;
                case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    key = "p";
                    break;
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    key = "l";
                    break;
                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    key = "j";
                    break;
                case KeyEvent.KEYCODE_MEDIA_STOP:
                    key = "Escape";
                    break;
                default:
                    break;
            }
            if (key != null) {
                sendKey(key);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onBackPressed() {
        if (web == null) {
            finish();
            return;
        }
        web.evaluateJavascript(CAN_GO_BACK, new ValueCallback<String>() {
            public void onReceiveValue(String value) {
                if ("true".equals(value)) {
                    sendKey("Escape");
                } else {
                    finish();
                }
            }
        });
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            Ui.immersive(getWindow());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.resumeTimers();
            web.onResume();
            web.requestFocus();
        }
        Ui.immersive(getWindow());
    }

    @Override
    protected void onPause() {
        if (web != null) {
            web.onPause();
            web.pauseTimers();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            root.removeView(web);
            web.loadUrl("about:blank");
            web.stopLoading();
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** The bundled page could not be loaded: say so instead of leaving a black screen. */
    private void failed() {
        if (messageShown) {
            return;
        }
        messageShown = true;
        root.post(new Runnable() {
            public void run() {
                showMessage("A interface HTML não foi encontrada nesta versão do aplicativo.");
            }
        });
    }

    /** Replaces the page by a short message (no WebView, or the bundled page is missing). */
    private void showMessage(String text) {
        messageShown = true;
        if (web != null) {
            root.removeView(web);
            web.destroy();
            web = null;
        }
        TextView message = new TextView(this);
        message.setText(text + "\n\nPressione Voltar para sair.");
        message.setTextColor(Color.WHITE);
        message.setTextSize(18f);
        message.setGravity(Gravity.CENTER);
        message.setPadding(48, 48, 48, 48);
        root.addView(message, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));
    }
}

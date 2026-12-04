package com.primeon.app.ui;

import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.primeon.app.model.Category;
import com.primeon.app.model.Episode;
import com.primeon.app.model.History;
import com.primeon.app.model.Media;
import com.primeon.app.model.MovieInfo;
import com.primeon.app.model.Profile;
import com.primeon.app.model.Programme;
import com.primeon.app.model.Season;
import com.primeon.app.model.Series;
import com.primeon.app.model.SeriesInfo;
import com.primeon.app.model.Settings;
import com.primeon.app.model.Stream;
import com.primeon.app.model.WatchList;
import com.primeon.app.net.Repository;
import com.primeon.app.net.XtreamApi;
import com.primeon.app.util.Texts;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The HTML view of PRIME ON: the page bundled in the APK (assets/web/prime-on.html), full
 * screen, in landscape, inside the same centered 16:9 box as the native screens.
 * <p>
 * The page is one self-contained file, so its layout, its navigation (D-pad, remote, touch),
 * its dialogs and its player work without the network. What it shows comes from the app:
 * <ul>
 * <li>when the page has finished loading, the real catalogue of the active profile
 * (categories, channels, movies, series, Watch List, history and progress) is handed to
 * {@code window.PrimeOn.setData(...)};</li>
 * <li>the page talks back through the {@code PrimeOnBridge} interface: {@code play} opens the
 * native player (ExoPlayer), {@code onOpenDetail} / {@code onSeasonSelected} load the real
 * episodes of a season ({@code window.PrimeOn.setEpisodes}), {@code onWatchListChanged},
 * {@code onHistoryAdded} and {@code onProgressSaved} store the changes in the Watch List and
 * in the history of the app;</li>
 * <li>the guide of the first channels is kept up to date with
 * {@code window.PrimeOn.setEpg}.</li>
 * </ul>
 * Keys: the remote goes straight to the page (arrows, OK / Enter, Tab). The Back key is the
 * page's Esc: it closes the player, the dialog or the menu, goes back to Home from an inner
 * screen and, when there is nothing left to close, leaves this screen. The media keys of
 * the remote become the shortcuts of the page's player.
 */
public class WebActivity extends BaseActivity {

    private static final String PAGE = "file:///android_asset/web/prime-on.html";
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /**
     * The page draws every item of a list at once (no virtual list): 1200 movies took about
     * half a second per drawing on a desktop and would take seconds on a TV box, and every
     * change of the Watch List draws the list again. So it gets the first items of each
     * list: what is in the Watch List and in the history always comes first. The native
     * screens keep the whole catalogue.
     */
    private static final int MAX_MOVIES = 400;
    private static final int MAX_SERIES = 300;
    private static final int MAX_CHANNELS = 500;
    /** The page keeps the 30 most recent entries of the history. */
    private static final int MAX_HISTORY = 30;
    /** Series of the history whose seasons are loaded to know the episode of each entry. */
    private static final int MAX_HISTORY_SERIES = 20;
    /** The guide is asked channel by channel, so only the first ones are followed. */
    private static final int MAX_EPG_CHANNELS = 30;
    private static final long EPG_REFRESH_MS = 120000L;
    private static final long EPG_GAP_MS = 150L;
    /** "Lançamentos": what the server added in the last days. */
    private static final long NEW_DAYS = 30L;
    /** Items of the first screens whose details (synopsis, backdrop, seasons) are loaded. */
    private static final int ENRICH_ITEMS = 6;

    /** True while the page has something that a Back press closes. */
    private static final String CAN_GO_BACK =
            "(function(){try{return !!(document.querySelector('#modal.on,.menuwrap.open,#player.on')"
                    + "||document.body.dataset.view!=='home'"
                    + "||(document.activeElement&&document.activeElement.tagName==='INPUT'))}"
                    + "catch(e){return false}})()";

    /**
     * True when the page is showing the data of the app (and not its built-in sample). It
     * answers with a boolean, because evaluateJavascript hands a text result back in quotes.
     */
    private static final String REAL_MODE =
            "(function(){try{return !!(window.PrimeOn&&window.PrimeOn.getState().realMode)}"
                    + "catch(e){return false}})()";

    /** Puts the D-pad on the first button of the hero when nothing has the focus yet. */
    private static final String FOCUS_HERO =
            "(function(){try{var a=document.activeElement;"
                    + "if(!a||a===document.body||a===document.documentElement){"
                    + "var b=document.querySelector('.hero .slide.on .btn.pri');"
                    + "if(b)b.focus({preventScroll:true});}}catch(e){}})()";

    /**
     * What the page needs to show a real catalogue without inventing anything. The page was
     * drawn around a sample list where every item has a year, an age, a duration, a rating
     * and a number of seasons, and it fills the gaps with defaults (the current year, "14+",
     * "90 min", "0.0", one season, a made-up TV programme). With the data of a panel most of
     * those gaps are real gaps, so:
     * <ul>
     * <li>the cards load their pictures only when they get close to the screen (the hero
     * always loads at once);</li>
     * <li>the parts that would show a default are hidden: the year, the age, the rating,
     * the duration of a movie (the app sends -1 until the panel tells it) and the seasons of
     * a series (until its episodes are loaded);</li>
     * <li>the "Restaurar dados de exemplo" item of the profile menu is taken out;</li>
     * <li>"Limpar histórico" and "Esvaziar Watch List" are forwarded to the app (the page
     * does not send an event for them).</li>
     * <li>the name shown in place of a channel logo stays on one line inside the logo
     * box: the page wraps it on two lines, and the second line runs over the name and
     * the badges of the card, so the font gets smaller until the line fits.</li>
     * </ul>
     * The drawing of the page is not touched; only the cards of the channels without a
     * logo get a smaller font.
     */
    private static final String NO_DATA_SHIM =
            "(function(){try{if(window.__poShim)return;window.__poShim=1;" +
            "var css='.po-hide{display:none!important}.chip:empty{display:none!important}"
                    + ".mcard.po-norate .rate,.mcard.po-norate .yr span:last-child"
                    + "{display:none!important}"
                    + ".clogo.l5.po-text{padding-left:6px;padding-right:6px}';" +
            "var st=document.createElement('style');st.textContent=css;document.head.appendChild(st);" +
            "var t=0;" +
            "function item(el){var c=el.closest('[data-key]');return c&&typeof ITEMS!=='undefined'?ITEMS[c.dataset.key]:null}" +
            "function metaItem(m){var s=m.closest('.slide'),x=null;" +
            "if(s&&typeof HERO!=='undefined')x=ITEMS[HERO[+s.dataset.i]];" +
            "else if(typeof MD!=='undefined'&&MD&&MD.key)x=ITEMS[MD.key];" +
            "return x}" +
            "function bridge(fn){try{var b=window.PrimeOnBridge||window.Android;if(b&&typeof b[fn]==='function')b[fn]('{}')}catch(_){}}" +
            "function hasEps(x){return !!(x.episodes&&Object.keys(x.episodes).some(function(k){return x.episodes[k].length}))}" +
            "function sweep(){t=0;var i,j,l,m,x,s,e,d,tn,q;" +
            "l=document.querySelectorAll('img:not([data-po-lazy])');" +
            "for(i=0;i<l.length;i++){m=l[i];m.setAttribute('data-po-lazy','1');if(!m.closest('.hero')){m.loading='lazy';m.decoding='async';}}" +
            "if(typeof ITEMS==='undefined')return;" +
            "l=document.querySelectorAll('.meta');" +
            "for(i=0;i<l.length;i++){m=l[i];x=metaItem(m);if(!x)continue;d=m.querySelectorAll('.dot');if(d.length<3)continue;" +
            "var y=!!x.year,a=!!x.age,g=!!(x.genres&&x.genres.length),h=x.kind==='movie'?x.min>=0:hasEps(x);" +
            "s=m.querySelector('.age');if(s)s.classList.toggle('po-hide',!a);" +
            "if(!h){tn=d[1].nextSibling;if(tn&&tn.nodeType===3)tn.nodeValue='';}" +
            "d[0].classList.toggle('po-hide',!(y&&a));" +
            "d[1].classList.toggle('po-hide',!(h&&(a||y)));" +
            "d[2].classList.toggle('po-hide',!(g&&(h||a||y)));}" +
            "l=document.querySelectorAll('.mcard');" +
            "for(i=0;i<l.length;i++){m=l[i];x=ITEMS[m.dataset.key];if(x)m.classList.toggle('po-norate',!(x.rating>0));}" +
            "l=document.querySelectorAll('.card .tag');" +
            "for(i=0;i<l.length;i++){m=l[i];x=item(m);if(!x)continue;" +
            "if(x.kind==='series'&&!hasEps(x)){m.classList.add('po-hide');continue;}" +
            "if(!x.age&&/\\+\\s*$/.test(m.textContent))m.textContent=m.textContent.replace(/\\s*\\u2022\\s*\\+?\\s*$/,'');}" +
            "l=document.querySelectorAll('.lc[data-key] small');" +
            "for(i=0;i<l.length;i++){m=l[i];x=item(m);if(x&&x.kind==='movie'&&x.min<0&&/^-?\\d+h/.test(m.textContent))m.textContent='';}" +
            "l=document.querySelectorAll('.ep[data-key]');" +
            "for(i=0;i<l.length;i++){m=l[i];x=ITEMS[m.dataset.key];if(!x||!x.episodes)continue;" +
            "s=x.episodes[+m.dataset.s]||[];e=null;" +
            "for(j=0;j<s.length;j++){if(s[j].n===+m.dataset.e){e=s[j];break;}}" +
            "if(e&&e.min<0){tn=m.querySelector('.tt small');if(tn)tn.textContent='T'+m.dataset.s+':E'+m.dataset.e;}}" +
            "l=document.querySelectorAll('.genres span');" +
            "for(i=0;i<l.length;i++){x=l[i].textContent.trim();if(x==='+'||x==='IMDb 0.0')l[i].classList.add('po-hide');}" +
            "l=document.querySelectorAll('.clogo');q=[];"
                    + "var vw=parseFloat(getComputedStyle(document.documentElement).getPropertyValue('--vw'))||12.8,"
                    + "base=Math.min(32,Math.max(16,2.3*vw));"
                    + "for(i=0;i<l.length;i++){m=l[i];"
                    + "if(m.firstElementChild){m.classList.remove('po-text');continue;}"
                    + "m.classList.add('po-text');m.style.whiteSpace='nowrap';"
                    + "var rg=document.createRange();rg.selectNodeContents(m);var b=rg.getBoundingClientRect(),"
                    + "cs=getComputedStyle(m),aw=m.clientWidth-parseFloat(cs.paddingLeft)-parseFloat(cs.paddingRight),"
                    + "fs=parseFloat(cs.fontSize),k=1;"
                    + "if(b.width>0&&aw>0&&fs>0&&b.width*base/fs>aw)k=aw/(b.width*base/fs);"
                    + "if(k<1)q.push([m,k]);}"
                    + "for(i=0;i<q.length;i++){q[i][0].style.fontSize="
                    + "'calc(clamp(16px,calc(2.3 * var(--vw)),32px) * '+(q[i][1]*0.98).toFixed(3)+')';}"
                    + "l=document.querySelectorAll('[data-act=\"reset\"]');" +
            "for(i=0;i<l.length;i++)l[i].remove();" +
            "if(typeof MD!=='undefined'&&MD&&MD.key&&typeof modalOn==='function'&&modalOn()){" +
            "x=ITEMS[MD.key];" +
            "if(x&&x.kind==='series'&&((x.episodes&&!hasEps(x))||x.__poErr)){" +
            "s=document.querySelector('#modal .mbody .empty');" +
            "if(s)s.textContent=x.__poErr?'Não foi possível carregar os episódios. Tente novamente.':'Esta série não tem episódios.';" +
            "l=document.querySelectorAll('#modal .seasons .tab');" +
            "for(i=0;i<l.length;i++)l[i].classList.add('po-hide');}}}" +
            "document.addEventListener('error',function(e){var m=e.target;"
                    + "if(!m||m.tagName!=='IMG'||!m.parentNode||!m.parentNode.classList.contains('clogo'))return;"
                    + "var c=m.closest('[data-key]'),x=c&&typeof ITEMS!=='undefined'?ITEMS[c.dataset.key]:null;"
                    + "if(x&&x.logo)m.alt=x.logo;},true);"
                    + "document.addEventListener('click',function(e){" +
            "var b=e.target&&e.target.closest?e.target.closest('[data-act]'):null;if(!b)return;" +
            "if(b.dataset.act==='clearHist')bridge('onHistoryCleared');" +
            "else if(b.dataset.act==='clearWL')bridge('onWatchListCleared');},true);" +
            "new MutationObserver(function(){if(!t)t=setTimeout(sweep,60);}).observe(document.documentElement,{childList:true,subtree:true});" +
            "sweep();" +
            "}catch(e){}})()";

    /**
     * Hands the catalogue to the page. The page fills a missing year and age with defaults,
     * so the lists of the items that have none are emptied before its first drawing (the
     * drawing function is wrapped for one call), and the page draws only once.
     */
    private static final String PUSH_PREFIX =
            "(function(){try{var a=";
    private static final String PUSH_AGES =
            ",b=";
    private static final String PUSH_DATA =
            ",r=window.render,done=false;" +
            "function blank(){if(done)return;done=true;if(window.render===w)window.render=r;" +
            "if(typeof ITEMS==='undefined')return;var i,it;" +
            "for(i=0;i<a.length;i++){it=ITEMS[a[i]];if(it)it.year='';}" +
            "for(i=0;i<b.length;i++){it=ITEMS[b[i]];if(it)it.age='';}}" +
            "function w(k){blank();return r.call(this,k);}" +
            "if(typeof r==='function')window.render=w;" +
            "window.PrimeOn&&window.PrimeOn.setData(";
    private static final String PUSH_SUFFIX =
            ");blank();}catch(e){}})()";

    /** Applies the details of some items to the objects the page already has. */
    private static final String PATCH_ITEMS_PREFIX = "(function(){try{var d=";
    private static final String PATCH_ITEMS_SUFFIX =
            ",k,n,f,it,vis=false;if(typeof ITEMS==='undefined')return;" +
            "for(k in d){it=ITEMS[k];if(!it)continue;f=d[k];for(n in f){it[n]=f[n];}" +
            "if(document.querySelector('[data-key=\"'+k+'\"]')||(typeof HERO!=='undefined'&&HERO.indexOf(k)>=0&&document.querySelector('.slide[data-i=\"'+HERO.indexOf(k)+'\"]')))vis=true;}" +
            "if(!vis)return;" +
            "if(typeof modalOn==='function'&&modalOn()){if(typeof renderModal==='function')renderModal();}" +
            "else if(typeof render==='function'&&!document.querySelector('#player.on')){render();}" +
            "}catch(e){}})()";

    /** Marks a series whose episodes could not be loaded (the dialog says so). */
    private static final String EPISODES_FAILED_PREFIX =
            "(function(){try{if(typeof ITEMS==='undefined')return;var it=ITEMS['s";
    private static final String EPISODES_FAILED_SUFFIX =
            "'];if(!it)return;it.__poErr=1;"
                    + "if(typeof modalOn==='function'&&modalOn()&&typeof MD!=='undefined'&&MD.key===it.key"
                    + "&&typeof renderModal==='function')renderModal();}catch(e){}})()";
    private static final String EPISODES_OK_PREFIX = "(function(){try{var it=ITEMS['s";
    private static final String EPISODES_OK_SUFFIX = "'];if(it)it.__poErr=0;}catch(e){}})()";

    /** Replaces the history and the progress of the page (after the native player changed them). */
    private static final String PATCH_HISTORY_PREFIX = "(function(){try{var d=";
    private static final String PATCH_HISTORY_SUFFIX =
            ";if(typeof HIST==='undefined'||typeof PROG==='undefined'||typeof LS==='undefined')return;"
                    + "HIST=d.history;PROG=d.progress;LS.set('po_hist',HIST);LS.set('po_prog',PROG);"
                    + "if(typeof render==='function')render();"
                    + "if(typeof modalOn==='function'&&modalOn())renderModal();"
                    + "}catch(e){}})()";

    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    private FrameLayout loading;
    private ProgressBar spinner;
    private TextView loadingText;
    private LinearLayout loadingButtons;
    private boolean messageShown;

    private volatile boolean finished;
    private volatile boolean pageReady;
    private boolean dataReady;
    private boolean dataSent;
    private boolean pageShown;
    private boolean backgroundStarted;
    private boolean truncated;
    private int sendAttempts;

    // ---- the catalogue of the active profile
    private Repository repo;
    private Profile profile;
    private String profileId = "";
    private int pendingLoads;
    private int loadFailures;
    private String loadError = "";

    private final List<Category> liveCategories = new ArrayList<Category>();
    private final List<Category> vodCategories = new ArrayList<Category>();
    private final List<Category> seriesCategories = new ArrayList<Category>();
    private final List<Stream> liveAll = new ArrayList<Stream>();
    private final List<Stream> moviesAll = new ArrayList<Stream>();
    private final List<Series> seriesAll = new ArrayList<Series>();

    /** What the app can play and what the page was given (adult categories may be hidden). */
    private final List<Stream> live = new ArrayList<Stream>();
    private final List<Stream> movies = new ArrayList<Stream>();
    private final List<Series> series = new ArrayList<Series>();
    private final List<Integer> liveOrder = new ArrayList<Integer>();
    private final List<Integer> movieOrder = new ArrayList<Integer>();
    private final List<Integer> seriesOrder = new ArrayList<Integer>();
    private final Map<Integer, Stream> liveById = new HashMap<Integer, Stream>();
    private final Map<Integer, Stream> movieById = new HashMap<Integer, Stream>();
    private final Map<Integer, Series> seriesById = new HashMap<Integer, Series>();
    private final Map<String, String> liveCategoryNames = new LinkedHashMap<String, String>();
    private final Map<String, String> vodCategoryNames = new LinkedHashMap<String, String>();
    private final Map<String, String> seriesCategoryNames = new LinkedHashMap<String, String>();

    /** What the page was given, and the details loaded since then. */
    private final List<Integer> sentMovies = new ArrayList<Integer>();
    private final List<Integer> sentSeries = new ArrayList<Integer>();
    private final List<Integer> sentChannels = new ArrayList<Integer>();
    private final List<String> heroKeys = new ArrayList<String>();
    private final List<String> blankYearKeys = new ArrayList<String>();
    private final List<String> blankAgeKeys = new ArrayList<String>();
    private final Map<Integer, SeriesInfo> seriesInfo = new HashMap<Integer, SeriesInfo>();
    private final Map<Integer, MovieInfo> movieInfo = new HashMap<Integer, MovieInfo>();
    private final Set<Integer> enriching = new HashSet<Integer>();
    private JSONObject pendingPatches = new JSONObject();
    private boolean patchScheduled;

    private String lastWatchListJson = "";
    private String lastHistoryJson = "";

    private final List<Integer> epgChannels = new ArrayList<Integer>();
    private final Map<Integer, String> epgSent = new HashMap<Integer, String>();
    private volatile boolean epgRunning;

    // ------------------------------------------------------------------ creation

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // landscape 16:9, whichever way the device is held (the manifest says the same)
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        setupContent(root);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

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

        // the page calls back into the app through this object
        web.addJavascriptInterface(new Bridge(), "PrimeOnBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                // the page never navigates: anything that is not the bundled page is refused
                return !PAGE.equals(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return request == null || !PAGE.equals(request.getUrl().toString());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!PAGE.equals(url)) {
                    return;
                }
                view.evaluateJavascript(NO_DATA_SHIM, null);
                pageReady = true;
                pushData();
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
        showLoading("Carregando catálogo…");
        web.loadUrl(PAGE);
        loadCatalogue();
    }

    // ------------------------------------------------------------------ loading overlay

    private void ensureLoading() {
        if (loading != null) {
            return;
        }
        loading = new FrameLayout(this);
        loading.setBackgroundColor(Ui.BG);
        loading.setClickable(true);
        loading.setFocusable(true);
        loading.setFocusableInTouchMode(true);

        LinearLayout box = Ui.column(this);
        box.setGravity(Gravity.CENTER);
        spinner = Ui.spinner(this);
        LinearLayout.LayoutParams spinnerParams = Ui.lp(WRAP, WRAP);
        spinnerParams.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(spinner, spinnerParams);

        loadingText = Ui.text(this, "", 9f, Ui.TEXT_DIM, Ui.inter(500));
        loadingText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams textParams = Ui.lp(WRAP, WRAP);
        textParams.topMargin = Ui.px(8);
        textParams.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(loadingText, textParams);

        loadingButtons = Ui.row(this);
        loadingButtons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(WRAP, WRAP);
        buttonsParams.topMargin = Ui.px(12);
        box.addView(loadingButtons, buttonsParams);

        loading.addView(box, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER));
        root.addView(loading, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    private void showLoading(String text) {
        ensureLoading();
        spinner.setVisibility(View.VISIBLE);
        loadingText.setTextColor(Ui.TEXT_DIM);
        loadingText.setText(text);
        loadingButtons.removeAllViews();
        showOverlay();
    }

    /** The catalogue could not be loaded: say why and offer to try again. */
    private void showError(String text, boolean retry) {
        ensureLoading();
        spinner.setVisibility(View.GONE);
        loadingText.setTextColor(Ui.TEXT);
        loadingText.setText(text);
        loadingButtons.removeAllViews();
        if (retry) {
            loadingButtons.addView(Ui.button(this, "Tentar novamente", true,
                    new View.OnClickListener() {
                        public void onClick(View v) {
                            loadCatalogue();
                        }
                    }), Ui.lp(WRAP, Ui.px(26)));
        }
        FrameLayout back = Ui.button(this, "Voltar", false, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        LinearLayout.LayoutParams backParams = Ui.lp(WRAP, Ui.px(26));
        backParams.leftMargin = Ui.px(6);
        loadingButtons.addView(back, backParams);
        showOverlay();
        if (loadingButtons.getChildCount() > 0) {
            loadingButtons.getChildAt(0).requestFocus();
        }
    }

    /** Shows the overlay and keeps the page under it from taking the focus. */
    private void showOverlay() {
        if (web != null) {
            web.setFocusable(false);
            web.setFocusableInTouchMode(false);
        }
        loading.setVisibility(View.VISIBLE);
        loading.requestFocus();
    }

    private void showPage() {
        if (pageShown) {
            return;
        }
        pageShown = true;
        if (loading != null) {
            loading.setVisibility(View.GONE);
        }
        if (web != null) {
            web.setFocusable(true);
            web.setFocusableInTouchMode(true);
            web.requestFocus();
        }
        if (truncated) {
            toast("Catálogo grande: a tela HTML mostra os primeiros itens de cada lista.");
        }
    }

    // ------------------------------------------------------------------ catalogue

    private void loadCatalogue() {
        repo = Repository.get(this);
        profile = repo.profile();
        if (profile == null || profile.host.length() == 0 || profile.username.length() == 0) {
            showError("Nenhum perfil cadastrado. Cadastre um código Xtream em Perfil.", false);
            return;
        }
        profileId = profile.id;
        pendingLoads = 6;
        loadFailures = 0;
        loadError = "";
        showLoading("Carregando catálogo…");

        repo.liveCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                liveCategories.clear();
                liveCategories.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
        repo.vodCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                vodCategories.clear();
                vodCategories.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
        repo.seriesCategories(new Call<List<Category>>() {
            public void onResult(List<Category> result) {
                seriesCategories.clear();
                seriesCategories.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
        repo.liveStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                liveAll.clear();
                liveAll.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
        repo.vodStreams(new Call<List<Stream>>() {
            public void onResult(List<Stream> result) {
                moviesAll.clear();
                moviesAll.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
        repo.series(new Call<List<Series>>() {
            public void onResult(List<Series> result) {
                seriesAll.clear();
                seriesAll.addAll(result);
                loaded();
            }

            public void onError(String message) {
                failed(message);
            }
        });
    }

    private void loaded() {
        if (finished) {
            return;
        }
        if (--pendingLoads > 0) {
            return;
        }
        if (loadFailures >= 6 || (liveAll.isEmpty() && moviesAll.isEmpty() && seriesAll.isEmpty())) {
            showError(loadError.length() > 0 ? loadError
                    : "Não foi possível carregar o catálogo.", true);
            return;
        }
        if (loadFailures > 0) {
            toast(loadError);
        }
        index();
        dataReady = true;
        pushData();
    }

    private void failed(String message) {
        if (finished) {
            return;
        }
        loadFailures++;
        loadError = message == null ? "" : message;
        loaded();
    }

    /** Indexes the lists by id and drops what the "hide adult categories" setting hides. */
    private void index() {
        boolean hideAdult = Settings.hideAdult(this);
        Set<String> hidden = new HashSet<String>();
        liveCategoryNames.clear();
        vodCategoryNames.clear();
        seriesCategoryNames.clear();
        for (Category c : liveCategories) {
            if (hideAdult && c.locked) {
                hidden.add("l:" + c.id);
                continue;
            }
            liveCategoryNames.put(c.id, c.name);
        }
        for (Category c : vodCategories) {
            if (hideAdult && c.locked) {
                hidden.add("m:" + c.id);
                continue;
            }
            vodCategoryNames.put(c.id, c.name);
        }
        for (Category c : seriesCategories) {
            if (hideAdult && c.locked) {
                hidden.add("s:" + c.id);
                continue;
            }
            seriesCategoryNames.put(c.id, c.name);
        }

        live.clear();
        liveOrder.clear();
        liveById.clear();
        for (Stream s : liveAll) {
            if (s.id == 0 || hidden.contains("l:" + s.categoryId)) {
                continue;
            }
            live.add(s);
            liveOrder.add(s.id);
            liveById.put(s.id, s);
        }
        movies.clear();
        movieOrder.clear();
        movieById.clear();
        for (Stream s : moviesAll) {
            if (s.id == 0 || hidden.contains("m:" + s.categoryId)) {
                continue;
            }
            movies.add(s);
            movieOrder.add(s.id);
            movieById.put(s.id, s);
        }
        series.clear();
        seriesOrder.clear();
        seriesById.clear();
        for (Series s : seriesAll) {
            if (s.id == 0 || hidden.contains("s:" + s.categoryId)) {
                continue;
            }
            series.add(s);
            seriesOrder.add(s.id);
            seriesById.put(s.id, s);
        }
    }

    // ------------------------------------------------------------------ data for the page

    /**
     * The JSON of {@code window.PrimeOn.setData}: the keys are "m&lt;id&gt;", "s&lt;id&gt;"
     * and "c&lt;id&gt;" (the stream, series and channel ids of the panel).
     */
    private String buildData() throws Exception {
        XtreamApi api = repo.api();
        long now = System.currentTimeMillis() / 1000L;

        // what has to be there whatever the limits are: the Watch List and the history
        Set<Integer> priorityLive = new HashSet<Integer>();
        Set<Integer> priorityMovies = new HashSet<Integer>();
        Set<Integer> prioritySeries = new HashSet<Integer>();
        for (String k : new WatchList(this, profileId).keys()) {
            int colon = k.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            int id = parseInt(k.substring(colon + 1), 0);
            String type = k.substring(0, colon);
            if ("l".equals(type)) {
                priorityLive.add(id);
            } else if ("m".equals(type)) {
                priorityMovies.add(id);
            } else if ("s".equals(type)) {
                prioritySeries.add(id);
            }
        }
        for (History.Entry e : History.load(this, profileId)) {
            if ("l".equals(e.type)) {
                priorityLive.add(e.id);
            } else if ("m".equals(e.type)) {
                priorityMovies.add(e.id);
            } else if ("e".equals(e.type)) {
                prioritySeries.add(e.parentId);
            }
        }

        sentMovies.clear();
        sentMovies.addAll(pickIds(movieOrder, priorityMovies, MAX_MOVIES));
        sentSeries.clear();
        sentSeries.addAll(pickIds(seriesOrder, prioritySeries, MAX_SERIES));
        sentChannels.clear();
        sentChannels.addAll(pickIds(liveOrder, priorityLive, MAX_CHANNELS));
        truncated = sentMovies.size() < movieOrder.size() || sentSeries.size() < seriesOrder.size()
                || sentChannels.size() < liveOrder.size();

        JSONArray moviesArray = new JSONArray();
        blankYearKeys.clear();
        blankAgeKeys.clear();
        for (int i = 0; i < sentMovies.size(); i++) {
            Stream movie = movieById.get(sentMovies.get(i));
            moviesArray.put(movieJson(movie, api, now, i));
            blankAgeKeys.add("m" + movie.id);
            if (parseInt(movie.year, 0) <= 0) {
                blankYearKeys.add("m" + movie.id);
            }
        }
        JSONArray seriesArray = new JSONArray();
        for (int i = 0; i < sentSeries.size(); i++) {
            Series show = seriesById.get(sentSeries.get(i));
            seriesArray.put(seriesJson(show, now, i));
            blankAgeKeys.add("s" + show.id);
            if (parseInt(show.year, 0) <= 0) {
                blankYearKeys.add("s" + show.id);
            }
        }
        JSONArray channelsArray = new JSONArray();
        for (int i = 0; i < sentChannels.size(); i++) {
            channelsArray.put(channelJson(liveById.get(sentChannels.get(i)), api, i));
        }
        if (epgChannels.isEmpty()) {
            for (int i = 0; i < sentChannels.size() && i < MAX_EPG_CHANNELS; i++) {
                epgChannels.add(sentChannels.get(i));
            }
        }

        // the highlights: what the server added most recently and that has a picture
        List<Featured> pool = new ArrayList<Featured>();
        for (Integer id : sentMovies) {
            Stream s = movieById.get(id);
            pool.add(new Featured("m" + id, s.added, s.icon));
        }
        for (Integer id : sentSeries) {
            Series s = seriesById.get(id);
            pool.add(new Featured("s" + id, s.added, s.cover));
        }
        Collections.sort(pool, new Comparator<Featured>() {
            public int compare(Featured a, Featured b) {
                return a.added > b.added ? -1 : (a.added < b.added ? 1 : 0);
            }
        });
        JSONArray hero = new JSONArray();
        heroKeys.clear();
        for (Featured f : pool) {
            if (hero.length() >= 4) {
                break;
            }
            if (f.image.length() > 0) {
                hero.put(f.key);
                heroKeys.add(f.key);
            }
        }
        if (hero.length() == 0) {
            for (Featured f : pool) {
                if (hero.length() >= 4) {
                    break;
                }
                hero.put(f.key);
                heroKeys.add(f.key);
            }
        }

        JSONObject categories = new JSONObject();
        categories.put("movies", nameCategories(vodCategoryNames));
        categories.put("series", nameCategories(seriesCategoryNames));
        categories.put("tv", idCategories(liveCategoryNames));

        JSONObject data = new JSONObject();
        data.put("useNativePlayer", true);
        JSONObject profileJson = new JSONObject();
        profileJson.put("name", profile.name != null && profile.name.length() > 0
                ? profile.name : profile.username);
        data.put("profile", profileJson);
        data.put("hero", hero);
        data.put("categories", categories);
        data.put("movies", moviesArray);
        data.put("series", seriesArray);
        data.put("channels", channelsArray);

        JSONArray watchList = watchListJson();
        data.put("watchlist", watchList);
        lastWatchListJson = watchList.toString();

        JSONObject history = historyJson();
        data.put("history", history.optJSONArray("history"));
        data.put("progress", history.optJSONObject("progress"));
        lastHistoryJson = history.toString();

        return safe(data.toString());
    }

    private JSONObject movieJson(Stream s, XtreamApi api, long now, int index) throws Exception {
        JSONObject o = new JSONObject();
        o.put("key", "m" + s.id);
        o.put("id", s.id);
        o.put("title", s.name == null ? "" : s.name);
        o.put("year", parseInt(s.year, 0));
        o.put("rating", parseDouble(s.rating, 0));
        o.put("age", "");
        o.put("min", -1);                 // -1: the panel has not told the duration yet
        o.put("genres", genres(vodCategoryNames.get(s.categoryId), null));
        o.put("poster", s.icon);
        o.put("backdrop", "");
        o.put("streamUrl", api.vodUrl(s.id, s.extension));
        o.put("desc", "");
        long days = daysSince(s.added, now);
        o.put("new", days >= 0 && days <= NEW_DAYS);
        o.put("days", days >= 0 ? days : 90 + index);
        return o;
    }

    private JSONObject seriesJson(Series s, long now, int index) throws Exception {
        JSONObject o = new JSONObject();
        o.put("key", "s" + s.id);
        o.put("id", s.id);
        o.put("title", s.name == null ? "" : s.name);
        o.put("year", parseInt(s.year, 0));
        o.put("age", "");
        o.put("seasons", 1);              // the page wants at least 1; hidden until it is known
        o.put("genres", genres(seriesCategoryNames.get(s.categoryId), null));
        o.put("poster", s.cover);
        o.put("backdrop", "");
        o.put("desc", s.plot);
        long days = daysSince(s.added, now);
        o.put("new", days >= 0 && days <= NEW_DAYS);
        o.put("days", days >= 0 ? days : 90 + index);
        return o;
    }

    private JSONObject channelJson(Stream s, XtreamApi api, int index) throws Exception {
        JSONObject o = new JSONObject();
        o.put("key", "c" + s.id);
        o.put("id", s.id);
        int number = s.num > 0 ? s.num : index + 1;
        o.put("n", number);
        o.put("num", String.valueOf(number));
        o.put("name", s.name == null ? "" : s.name);
        o.put("logo", shortLogo(s.name));
        o.put("logoUrl", s.icon);
        o.put("cat", s.categoryId.length() > 0 ? s.categoryId : "abe");
        o.put("streamUrl", api.liveUrl(s.id, s.extension));
        // no guide yet: an empty "now playing" instead of a made-up programme
        JSONObject now = new JSONObject();
        now.put("name", " ");
        now.put("progress", 0);
        o.put("epgNow", now);
        return o;
    }

    /**
     * The text a channel shows when it has no picture: the name itself when it is short (as
     * in the sample list of the page, whose longest logo has 11 letters), its initials
     * otherwise. The whole name is always written under the logo.
     */
    private static String shortLogo(String name) {
        if (name == null) {
            return "";
        }
        String s = name.trim();
        if (s.length() <= 11) {
            return s.toUpperCase(Locale.US);     // the page shrinks the text to the box
        }
        StringBuilder out = new StringBuilder();
        String[] words = s.split("[\\s\\-_.:/]+");
        for (int i = 0; i < words.length && out.length() < 4; i++) {
            for (int j = 0; j < words[i].length(); j++) {
                char c = words[i].charAt(j);
                if (Character.isLetterOrDigit(c)) {
                    out.append(Character.toUpperCase(c));
                    break;
                }
            }
        }
        if (out.length() == 0) {
            return s.substring(0, Math.min(4, s.length())).toUpperCase(Locale.US);
        }
        return out.toString();
    }

    /** The Watch List of the app as the page keys, newest first. */
    private JSONArray watchListJson() {
        JSONArray out = new JSONArray();
        List<String> keys = new WatchList(this, profileId).keys();
        for (int i = keys.size() - 1; i >= 0; i--) {
            String pageKey = pageKey(keys.get(i));
            if (pageKey != null && known(pageKey)) {
                out.put(pageKey);
            }
        }
        return out;
    }

    /** {@code {"history": [...], "progress": {...}}} of the app, in the format of the page. */
    private JSONObject historyJson() throws Exception {
        JSONArray history = new JSONArray();
        JSONObject progress = new JSONObject();
        Set<String> seen = new HashSet<String>();
        long now = System.currentTimeMillis();
        for (History.Entry e : History.load(this, profileId)) {
            if (history.length() >= MAX_HISTORY) {
                break;
            }
            String key = null;
            String progressKey = null;
            JSONObject ctx = null;
            if ("l".equals(e.type)) {
                if (liveById.containsKey(e.id)) {
                    key = "c" + e.id;
                    progressKey = key;
                }
            } else if ("m".equals(e.type)) {
                if (movieById.containsKey(e.id)) {
                    key = "m" + e.id;
                    progressKey = key;
                }
            } else if ("e".equals(e.type)) {
                // the season and the number of the episode come from the details of the series
                SeriesInfo info = seriesInfo.get(e.parentId);
                if (info != null && seriesById.containsKey(e.parentId)) {
                    int[] position = seasonAndNumber(info, e.id);
                    if (position != null) {
                        key = "s" + e.parentId;
                        ctx = new JSONObject();
                        ctx.put("s", position[0]);
                        ctx.put("e", position[1]);
                        progressKey = key + "|" + position[0] + "|" + position[1];
                    }
                }
            }
            if (key == null) {
                continue;
            }
            float p = e.progress();
            if (progressKey != null && p >= 0f) {
                progress.put(progressKey, Math.round(p * 1000f) / 1000f);
            }
            // the page keeps one entry per item: the most recent episode of a series
            if (!seen.add(key)) {
                continue;
            }
            JSONObject o = new JSONObject();
            o.put("key", key);
            o.put("t", e.time > 0 ? e.time : now);
            o.put("ctx", ctx == null ? JSONObject.NULL : ctx);
            history.put(o);
            if (progressKey != null && p >= 0f) {
                progress.put(progressKey, Math.round(p * 1000f) / 1000f);
            }
        }
        JSONObject out = new JSONObject();
        out.put("history", history);
        out.put("progress", progress);
        return out;
    }

    /** Hands the catalogue to the page as soon as both are ready. */
    private void pushData() {
        if (!pageReady || !dataReady || dataSent || web == null || finished) {
            return;
        }
        String json;
        try {
            json = buildData();
        } catch (Exception e) {
            showError("Não foi possível preparar os dados do catálogo.", true);
            return;
        }
        try {
            String years = safe(new JSONArray(blankYearKeys).toString());
            String ages = safe(new JSONArray(blankAgeKeys).toString());
            web.evaluateJavascript(PUSH_PREFIX + years + PUSH_AGES + ages + PUSH_DATA + json
                    + PUSH_SUFFIX, null);
        } catch (Exception e) {
            showError("Não foi possível preparar os dados do catálogo.", true);
            return;
        }
        dataSent = true;
        web.evaluateJavascript(REAL_MODE, new ValueCallback<String>() {
            public void onReceiveValue(String value) {
                if (finished) {
                    return;
                }
                if (!"true".equals(value)) {
                    if (sendAttempts++ < 5) {
                        // the page was not ready for the data: try again in a moment
                        dataSent = false;
                        root.postDelayed(new Runnable() {
                            public void run() {
                                pushData();
                            }
                        }, 300L);
                        return;
                    }
                    // never show the sample list of the page in place of the catalogue
                    showError("A interface HTML não recebeu os dados do catálogo.", false);
                    return;
                }
                web.evaluateJavascript(FOCUS_HERO, null);
                showPage();
                startBackground();
            }
        });
    }

    /** Details, episodes, history and guide of what the first screens show. */
    private void startBackground() {
        if (backgroundStarted) {
            return;
        }
        backgroundStarted = true;

        Set<String> keys = new LinkedHashSet<String>(heroKeys);
        for (int i = 0; i < sentMovies.size() && i < ENRICH_ITEMS; i++) {
            keys.add("m" + sentMovies.get(i));
        }
        for (int i = 0; i < sentSeries.size() && i < ENRICH_ITEMS; i++) {
            keys.add("s" + sentSeries.get(i));
        }
        keys.addAll(bestRated(sentMovies, ENRICH_ITEMS));
        keys.addAll(newest(sentMovies, sentSeries, ENRICH_ITEMS));
        for (String key : keys) {
            if (key.charAt(0) == 'm') {
                enrichMovie(idOf(key));
            } else {
                loadEpisodes(idOf(key), 1, true, true);
            }
        }

        // the history of the app stores the episode id: the series tells which season it is
        int count = 0;
        Set<Integer> ids = new LinkedHashSet<Integer>();
        for (History.Entry e : History.load(this, profileId)) {
            if ("e".equals(e.type)) {
                ids.add(e.parentId);
            }
        }
        for (Integer id : ids) {
            if (count++ >= MAX_HISTORY_SERIES) {
                break;
            }
            if (seriesById.containsKey(id) && !seriesInfo.containsKey(id)) {
                loadEpisodes(id, 1, true, true);
            }
        }

        sendEpg();
    }

    // ------------------------------------------------------------------ details of an item

    /** Loads the details of a movie (synopsis, backdrop, duration, classification). */
    private void enrichMovie(final int id) {
        final Stream movie = movieById.get(id);
        if (movie == null || movieInfo.containsKey(id) || !enriching.add(id)) {
            return;
        }
        repo.vodInfo(id, new Call<MovieInfo>() {
            public void onResult(MovieInfo info) {
                if (finished) {
                    return;
                }
                movieInfo.put(id, info);
                patchMovie(movie, info);
            }

            public void onError(String message) {
                // the card keeps the data of the list
            }
        });
    }

    /** Sends to the page what the panel knows about a movie beyond the list. */
    private void patchMovie(Stream movie, MovieInfo info) {
        try {
            JSONObject fields = moviePatch(movie, info);
            if (fields.length() > 0) {
                queuePatch("m" + movie.id, fields);
            }
        } catch (Exception ignored) {
            // the card keeps the data of the list
        }
    }

    private JSONObject moviePatch(Stream movie, MovieInfo info) throws Exception {
        JSONObject f = new JSONObject();
        if (info.plot.length() > 0) {
            f.put("desc", info.plot);
        }
        if (info.backdrop.length() > 0) {
            f.put("backdrop", info.backdrop);
        }
        if (info.cover.length() > 0 && (movie.icon == null || movie.icon.length() == 0)) {
            f.put("poster", info.cover);
        }
        long seconds = info.durationSeconds > 0 ? info.durationSeconds
                : parseDurationSeconds(info.duration);
        if (seconds > 0) {
            f.put("min", Math.max(1, Math.round(seconds / 60f)));
        }
        String age = ageLabel(info.age);
        if (age.length() > 0) {
            f.put("age", age);
        }
        int year = parseInt(info.year, 0);
        if (year > 0) {
            f.put("year", year);
        }
        double rating = parseDouble(info.rating, 0);
        if (rating > 0) {
            f.put("rating", rating);
        }
        JSONArray genres = genres(vodCategoryNames.get(movie.categoryId), info.genre);
        if (genres.length() > 1) {
            f.put("genres", genres);
        }
        return f;
    }

    private JSONObject seriesPatch(Series s, SeriesInfo info) throws Exception {
        JSONObject f = new JSONObject();
        if (info.plot.length() > 0) {
            f.put("desc", info.plot);
        }
        if (info.backdrop.length() > 0) {
            f.put("backdrop", info.backdrop);
        }
        if (info.cover.length() > 0 && (s.cover == null || s.cover.length() == 0)) {
            f.put("poster", info.cover);
        }
        String age = ageLabel(info.age);
        if (age.length() > 0) {
            f.put("age", age);
        }
        int year = parseInt(info.year, 0);
        if (year > 0) {
            f.put("year", year);
        }
        double rating = parseDouble(info.rating, 0);
        if (rating > 0) {
            f.put("rating", rating);
        }
        JSONArray genres = genres(seriesCategoryNames.get(s.categoryId), info.genre);
        if (genres.length() > 1) {
            f.put("genres", genres);
        }
        return f;
    }

    /**
     * Loads the real episodes of a series and sends them to the page. The dialog of a series
     * needs every season (it draws one tab per season), so {@code all} is used when the
     * dialog opens and the single season when the user picks another one.
     */
    private void loadEpisodes(final int seriesId, final int season, final boolean all) {
        loadEpisodes(seriesId, season, all, false);
    }

    /**
     * @param quiet no message when the panel fails to answer (the first screens load some
     *              series in the background, without the user asking for them)
     */
    private void loadEpisodes(final int seriesId, final int season, final boolean all,
                              final boolean quiet) {
        final Series s = seriesById.get(seriesId);
        if (s == null) {
            return;
        }
        SeriesInfo cached = seriesInfo.get(seriesId);
        if (cached != null) {
            sendEpisodes(s, cached, season, all);
            return;
        }
        repo.seriesInfo(seriesId, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo info) {
                if (finished) {
                    return;
                }
                seriesInfo.put(seriesId, info);
                sendEpisodes(s, info, season, all);
            }

            public void onError(String message) {
                if (!finished) {
                    if (!quiet) {
                        toast("Não foi possível carregar os episódios desta série.");
                    }
                    if (web != null) {
                        web.evaluateJavascript(EPISODES_FAILED_PREFIX + s.id + EPISODES_FAILED_SUFFIX,
                                null);
                    }
                }
            }
        });
    }

    private void sendEpisodes(Series s, SeriesInfo info, int season, boolean all) {
        if (web == null || finished) {
            return;
        }
        try {
            XtreamApi api = repo.api();
            web.evaluateJavascript(EPISODES_OK_PREFIX + s.id + EPISODES_OK_SUFFIX, null);
            for (Season se : info.seasons) {
                if (se.number < 1 || (!all && se.number != season)) {
                    continue;
                }
                String json = safe(episodesJson(s, info, se.number, api).toString());
                web.evaluateJavascript("window.PrimeOn && window.PrimeOn.setEpisodes('s" + s.id
                        + "', " + se.number + ", " + json + ");", null);
            }
            if (info.seasons.isEmpty()) {
                // loaded, and the panel has no season for it: the dialog says so
                web.evaluateJavascript("window.PrimeOn && window.PrimeOn.setEpisodes('s" + s.id
                        + "', 1, []);", null);
            }
            JSONObject fields = seriesPatch(s, info);
            if (fields.length() > 0) {
                queuePatch("s" + s.id, fields);
            }
        } catch (Exception e) {
            toast("Não foi possível carregar os episódios desta série.");
        }
        scheduleHistorySync(1500L);
    }

    private JSONArray episodesJson(Series s, SeriesInfo info, int season, XtreamApi api)
            throws Exception {
        JSONArray out = new JSONArray();
        List<Episode> list = info.episodesOf(season);
        for (int i = 0; i < list.size(); i++) {
            Episode e = list.get(i);
            JSONObject o = new JSONObject();
            o.put("n", episodeNumber(e, i));
            o.put("title", e.title);
            long seconds = parseDurationSeconds(e.duration);
            o.put("min", seconds > 0 ? Math.max(1, Math.round(seconds / 60f)) : -1);
            o.put("streamUrl", api.episodeUrl(e.id, e.extension));
            o.put("poster", e.cover != null && e.cover.length() > 0 ? e.cover : s.cover);
            out.put(o);
        }
        return out;
    }

    /** The number the page shows and matches: the panel's, or the position in the season. */
    private static int episodeNumber(Episode e, int index) {
        return e.number > 0 ? e.number : index + 1;
    }

    private static int[] seasonAndNumber(SeriesInfo info, int episodeId) {
        for (Season se : info.seasons) {
            List<Episode> list = info.episodesOf(se.number);
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id == episodeId) {
                    return new int[]{se.number, episodeNumber(list.get(i), i)};
                }
            }
        }
        return null;
    }

    private Episode findEpisode(SeriesInfo info, int season, int number) {
        List<Episode> list = info.episodesOf(season);
        for (int i = 0; i < list.size(); i++) {
            if (episodeNumber(list.get(i), i) == number) {
                return list.get(i);
            }
        }
        return null;
    }

    /** Sends the pending details to the page in one go. */
    private void queuePatch(String key, JSONObject fields) {
        try {
            pendingPatches.put(key, fields);
        } catch (Exception e) {
            return;
        }
        if (!patchScheduled) {
            patchScheduled = true;
            root.postDelayed(flushPatches, 500L);
        }
    }

    private final Runnable flushPatches = new Runnable() {
        public void run() {
            patchScheduled = false;
            if (web == null || finished || pendingPatches.length() == 0) {
                return;
            }
            String json = safe(pendingPatches.toString());
            pendingPatches = new JSONObject();
            web.evaluateJavascript(PATCH_ITEMS_PREFIX + json + PATCH_ITEMS_SUFFIX, null);
        }
    };

    // ------------------------------------------------------------------ history and Watch List

    /** After the native player changed them: the page shows the Watch List and the history. */
    private void syncFromNative() {
        if (!dataSent || web == null || finished) {
            return;
        }
        try {
            String signature = watchListJson().toString();
            if (!signature.equals(lastWatchListJson)) {
                lastWatchListJson = signature;
                web.evaluateJavascript("window.PrimeOn && window.PrimeOn.setWatchList("
                        + safe(signature) + ");", null);
            }
        } catch (Exception ignored) {
            // the page keeps what it has
        }
        scheduleHistorySync(300L);
    }

    private void scheduleHistorySync(long delay) {
        if (!dataSent || finished) {
            return;
        }
        root.removeCallbacks(syncHistory);
        root.postDelayed(syncHistory, delay);
    }

    private final Runnable syncHistory = new Runnable() {
        public void run() {
            if (web == null || finished || !dataSent) {
                return;
            }
            try {
                JSONObject history = historyJson();
                String signature = history.toString();
                if (!signature.equals(lastHistoryJson)) {
                    lastHistoryJson = signature;
                    web.evaluateJavascript(PATCH_HISTORY_PREFIX + safe(signature)
                            + PATCH_HISTORY_SUFFIX, null);
                }
            } catch (Exception ignored) {
                // the page keeps what it has
            }
        }
    };

    /** Stores in the app what the page did to its Watch List. */
    private void saveWatchList(JSONObject o) {
        WatchList list = new WatchList(this, profileId);
        JSONArray page = o.optJSONArray("watchlist");
        if (page != null) {
            Set<String> wanted = new LinkedHashSet<String>();
            for (int i = 0; i < page.length(); i++) {
                String nativeKey = nativeKey(page.optString(i, ""));
                if (nativeKey != null) {
                    wanted.add(nativeKey);
                }
            }
            // only what the page was given can be compared: an item of a hidden category
            // is not in the page, and must not leave the list of the app
            for (String k : new ArrayList<String>(list.keys())) {
                if (!wanted.contains(k) && known(pageKey(k))) {
                    list.remove(k);
                }
            }
            for (String k : wanted) {
                if (!list.has(k)) {
                    list.toggle(k);
                }
            }
        } else {
            String nativeKey = nativeKey(o.optString("key", ""));
            if (nativeKey == null) {
                return;
            }
            if (o.optBoolean("inWatchList", false) != list.has(nativeKey)) {
                list.toggle(nativeKey);
            }
        }
        try {
            lastWatchListJson = watchListJson().toString();
        } catch (Exception ignored) {
            // the next resume compares again
        }
    }

    /** The page's "Limpar histórico": the same as the native setting. */
    private void clearHistory() {
        if (profileId.length() == 0) {
            return;
        }
        History.clear(this, profileId);
        try {
            lastHistoryJson = historyJson().toString();
        } catch (Exception ignored) {
            lastHistoryJson = "";
        }
    }

    /** The page's "Esvaziar Watch List": the same as the native setting. */
    private void clearWatchList() {
        if (profileId.length() == 0) {
            return;
        }
        History.clearWatchList(this, profileId);
        lastWatchListJson = "[]";
    }

    /** The page opened an item: a channel goes straight to the history of the app. */
    private void recordHistory(String key) {
        if (key.startsWith("c")) {
            Stream channel = liveById.get(idOf(key));
            if (channel != null) {
                // movies and episodes are stored by the native player, with the real position
                History.record(this, profileId, liveMedia(channel), 0, 0);
            }
        }
    }

    /** The page's own player saved how much of an item was watched. */
    private void saveProgress(final String key, final int season, final int episode,
                              final double progress) {
        if (!(progress >= 0) || progress > 1 || key.length() < 2) {
            return;
        }
        if (key.charAt(0) == 'm') {
            final Stream movie = movieById.get(idOf(key));
            if (movie == null) {
                return;
            }
            long duration = durationOfMovie(movie.id);
            if (duration > 0) {
                recordProgress(movieMedia(movie), progress, duration);
                return;
            }
            // the list has no duration: ask the panel, then store the position
            repo.vodInfo(movie.id, new Call<MovieInfo>() {
                public void onResult(MovieInfo info) {
                    if (finished) {
                        return;
                    }
                    movieInfo.put(movie.id, info);
                    patchMovie(movie, info);
                    long d = durationOfMovie(movie.id);
                    if (d > 0) {
                        recordProgress(movieMedia(movie), progress, d);
                    }
                }

                public void onError(String message) {
                    // without a duration a fraction cannot be stored as a position
                }
            });
        } else if (key.charAt(0) == 's') {
            Series s = seriesById.get(idOf(key));
            if (s == null) {
                return;
            }
            SeriesInfo info = seriesInfo.get(s.id);
            if (info == null) {
                // the next save (the page saves when its player closes) stores it
                loadEpisodes(s.id, season, true);
                return;
            }
            Episode e = findEpisode(info, season, episode);
            if (e == null) {
                return;
            }
            long duration = durationOfEpisode(e);
            if (duration > 0) {
                recordProgress(episodeMedia(s, e), progress, duration);
            }
        }
    }

    /** Same rules as the native player: nothing at the start, nothing at the very end. */
    private void recordProgress(Media media, double progress, long duration) {
        long position = (long) Math.round(progress * duration);
        if (progress >= 0.95 || position >= duration - 15000L) {
            History.remove(this, profileId, media.type(), media.id);
        } else if (position >= History.MIN_RESUME_MS) {
            History.record(this, profileId, media, position, duration);
        }
    }

    private long durationOfMovie(int id) {
        MovieInfo info = movieInfo.get(id);
        if (info != null) {
            long seconds = info.durationSeconds > 0 ? info.durationSeconds
                    : parseDurationSeconds(info.duration);
            if (seconds > 0) {
                return seconds * 1000L;
            }
        }
        History.Entry entry = History.find(History.load(this, profileId), "m", id);
        return entry != null && entry.duration > 0 ? entry.duration : 0L;
    }

    private long durationOfEpisode(Episode e) {
        long seconds = parseDurationSeconds(e.duration);
        if (seconds > 0) {
            return seconds * 1000L;
        }
        History.Entry entry = History.find(History.load(this, profileId), "e", e.id);
        return entry != null && entry.duration > 0 ? entry.duration : 0L;
    }

    // ------------------------------------------------------------------ guide (EPG)

    /** Asks the panel for the current programme of the followed channels, off the main thread. */
    private void sendEpg() {
        if (epgRunning || epgChannels.isEmpty() || finished || repo == null) {
            return;
        }
        epgRunning = true;
        new Thread(new Runnable() {
            public void run() {
                try {
                    fetchEpg();
                } finally {
                    epgRunning = false;
                }
            }
        }, "primeon-web-epg").start();
    }

    private void fetchEpg() {
        XtreamApi api = repo.api();
        JSONObject map = new JSONObject();
        for (int i = 0; i < epgChannels.size() && !finished; i++) {
            int id = epgChannels.get(i).intValue();
            try {
                String raw = api.fetch(api.actionUrl(XtreamApi.ACTION_SHORT_EPG, "stream_id=" + id));
                Programme programme = Epg.currentOf(XtreamApi.parseEpg(raw));
                if (programme != null && programme.title != null
                        && programme.title.trim().length() > 0) {
                    float fraction = Epg.fraction(programme);
                    double progress = Math.round((fraction < 0f ? 0.5f : fraction) * 1000f) / 1000d;
                    String signature = programme.title + "|" + progress;
                    if (!signature.equals(epgSent.get(id))) {
                        epgSent.put(id, signature);
                        JSONObject entry = new JSONObject();
                        entry.put("name", programme.title);
                        entry.put("progress", progress);
                        map.put("c" + id, entry);
                    }
                }
            } catch (Exception ignored) {
                // a channel without a guide keeps an empty "now playing"
            }
            try {
                Thread.sleep(EPG_GAP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        if (map.length() == 0) {
            return;
        }
        final String json = safe(map.toString());
        root.post(new Runnable() {
            public void run() {
                if (web != null && !finished) {
                    web.evaluateJavascript("window.PrimeOn && window.PrimeOn.setEpg(" + json + ");",
                            null);
                }
            }
        });
    }

    private final Runnable epgRefresh = new Runnable() {
        public void run() {
            sendEpg();
            if (!finished) {
                root.postDelayed(this, EPG_REFRESH_MS);
            }
        }
    };

    // ------------------------------------------------------------------ native player

    /** Opens the native player on the item the page asked for. */
    private void startNative(String key, int season, int episode, String url, String title) {
        if (!dataReady || key.length() < 2) {
            return;
        }
        int id = idOf(key);
        char type = key.charAt(0);
        if (type == 'c') {
            Stream channel = liveById.get(id);
            if (channel == null) {
                toast("Este canal não está mais disponível.");
                return;
            }
            // the channels of the same category (all of them when it has none), so CH+ /
            // CH- walk through that list as they do in the native screens
            List<Media> playlist = new ArrayList<Media>();
            int index = -1;
            for (Stream s : live) {
                if (!s.categoryId.equals(channel.categoryId)) {
                    continue;
                }
                if (s.id == channel.id) {
                    index = playlist.size();
                }
                playlist.add(liveMedia(s));
            }
            if (index < 0) {
                playlist.clear();
                for (Stream s : live) {
                    if (s.id == channel.id) {
                        index = playlist.size();
                    }
                    playlist.add(liveMedia(s));
                }
            }
            if (index < 0) {
                playlist.add(liveMedia(channel));
                index = 0;
            }
            PlayerActivity.start(this, playlist, index, profileId);
        } else if (type == 'm') {
            Stream movie = movieById.get(id);
            if (movie == null) {
                toast("Este filme não está mais disponível.");
                return;
            }
            PlayerActivity.start(this, Collections.singletonList(movieMedia(movie)), 0, profileId);
        } else if (type == 's') {
            Series s = seriesById.get(id);
            if (s == null) {
                toast("Esta série não está mais disponível.");
                return;
            }
            playSeries(s, season, episode, url, title);
        }
    }

    private void playSeries(final Series s, final int season, final int episode,
                            final String url, final String title) {
        SeriesInfo info = seriesInfo.get(s.id);
        if (info != null) {
            startSeries(s, info, season, episode, url, title);
            return;
        }
        toast("Carregando episódios…");
        repo.seriesInfo(s.id, new Call<SeriesInfo>() {
            public void onResult(SeriesInfo result) {
                if (finished) {
                    return;
                }
                seriesInfo.put(s.id, result);
                startSeries(s, result, season, episode, url, title);
            }

            public void onError(String message) {
                if (!finished) {
                    startSingle(url, title, s.name);
                }
            }
        });
    }

    private void startSeries(Series s, SeriesInfo info, int season, int episode, String url,
                             String title) {
        // the whole series as playlist, so "next" works as in the page
        List<Media> playlist = new ArrayList<Media>();
        int index = -1;
        int firstOfSeason = -1;
        for (Season se : info.seasons) {
            List<Episode> list = info.episodesOf(se.number);
            for (int i = 0; i < list.size(); i++) {
                Episode e = list.get(i);
                if (se.number == season) {
                    if (firstOfSeason < 0) {
                        firstOfSeason = playlist.size();
                    }
                    if (episodeNumber(e, i) == episode) {
                        index = playlist.size();
                    }
                }
                playlist.add(episodeMedia(s, e));
            }
        }
        if (playlist.isEmpty()) {
            startSingle(url, title, s.name);
            return;
        }
        if (index < 0) {
            index = firstOfSeason >= 0 ? firstOfSeason : 0;
        }
        PlayerActivity.start(this, playlist, index, profileId);
    }

    /** Last resort: the address the page already had for the episode. */
    private void startSingle(String url, String title, String subtitle) {
        if (url == null || url.length() == 0) {
            toast("Esta série ainda não tem episódios.");
            return;
        }
        Media m = new Media();
        m.kind = Media.KIND_EPISODE;
        m.title = title == null ? "" : title;
        m.subtitle = subtitle;
        m.url = url;
        m.urls.add(url);
        PlayerActivity.start(this, Collections.singletonList(m), 0, profileId);
    }

    private Media liveMedia(Stream s) {
        Media m = new Media();
        m.kind = Media.KIND_LIVE;
        m.id = s.id;
        m.title = s.name;
        m.image = s.icon;
        m.urls = repo.api().liveUrls(s.id, s.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
        m.mime = Media.mimeFor(s.extension, "ts");
        return m;
    }

    private Media movieMedia(Stream s) {
        Media m = new Media();
        m.kind = Media.KIND_MOVIE;
        m.id = s.id;
        m.title = s.name;
        m.subtitle = s.year == null ? "" : s.year;
        m.image = s.icon;
        m.urls = repo.api().vodUrls(s.id, s.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
        m.mime = Media.mimeFor(s.extension, "mp4");
        return m;
    }

    private Media episodeMedia(Series s, Episode e) {
        Media m = new Media();
        m.kind = Media.KIND_EPISODE;
        m.id = e.id;
        m.parentId = s.id;
        m.title = e.title;
        m.subtitle = s.name;
        m.image = e.cover == null || e.cover.length() == 0 ? s.cover : e.cover;
        m.urls = repo.api().episodeUrls(e.id, e.extension);
        m.url = m.urls.isEmpty() ? "" : m.urls.get(0);
        m.mime = Media.mimeFor(e.extension, "mp4");
        return m;
    }

    // ------------------------------------------------------------------ the page -> the app

    /** {@code window.PrimeOnBridge}: every method runs on a background thread of the WebView. */
    public final class Bridge {

        /** {@code {key, id, kind, title, streamUrl, season, episode, progress}} -> the player. */
        @JavascriptInterface
        public boolean play(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return true;
            }
            final String key = o.optString("key", "");
            final int season = o.optInt("season", 0);
            final int episode = o.optInt("episode", 0);
            final String url = o.optString("streamUrl", "");
            final String title = o.optString("title", "");
            runOnUi(new Runnable() {
                public void run() {
                    startNative(key, season, episode, url, title);
                }
            });
            return true;
        }

        /** {@code {key, kind, season}}: the dialog of a movie or of a series was opened. */
        @JavascriptInterface
        public void onOpenDetail(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return;
            }
            runOnUi(new Runnable() {
                public void run() {
                    String key = o.optString("key", "");
                    if (key.startsWith("s")) {
                        loadEpisodes(idOf(key), o.optInt("season", 1), true);
                    } else if (key.startsWith("m")) {
                        enrichMovie(idOf(key));
                    }
                }
            });
        }

        /** {@code {key, season}}: another season was picked in the dialog of a series. */
        @JavascriptInterface
        public void onSeasonSelected(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return;
            }
            runOnUi(new Runnable() {
                public void run() {
                    String key = o.optString("key", "");
                    if (key.startsWith("s")) {
                        loadEpisodes(idOf(key), o.optInt("season", 1), false);
                    }
                }
            });
        }

        /** {@code {key, inWatchList, watchlist}}: the Watch List of the page changed. */
        @JavascriptInterface
        public void onWatchListChanged(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return;
            }
            runOnUi(new Runnable() {
                public void run() {
                    saveWatchList(o);
                }
            });
        }

        /** {@code {key, ctx}}: the page is going to play an item. */
        @JavascriptInterface
        public void onHistoryAdded(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return;
            }
            runOnUi(new Runnable() {
                public void run() {
                    recordHistory(o.optString("key", ""));
                }
            });
        }

        /** {@code {key, pid, progress, ctx}}: the page's player stored how much was watched. */
        @JavascriptInterface
        public void onProgressSaved(String json) {
            final JSONObject o = parse(json);
            if (o == null) {
                return;
            }
            final String key = o.optString("key", "");
            final JSONObject ctx = o.optJSONObject("ctx");
            final int season = ctx != null ? ctx.optInt("s", 0) : 0;
            final int episode = ctx != null ? ctx.optInt("e", 0) : 0;
            final double progress = o.optDouble("progress", -1);
            runOnUi(new Runnable() {
                public void run() {
                    saveProgress(key, season, episode, progress);
                }
            });
        }

        /** The page's "Limpar histórico" (the page itself sends no event for it). */
        @JavascriptInterface
        public void onHistoryCleared(String json) {
            runOnUi(new Runnable() {
                public void run() {
                    clearHistory();
                }
            });
        }

        /** The page's "Esvaziar Watch List" (the page itself sends no event for it). */
        @JavascriptInterface
        public void onWatchListCleared(String json) {
            runOnUi(new Runnable() {
                public void run() {
                    clearWatchList();
                }
            });
        }

        /** The page finished loading: the catalogue can be handed to it. */
        @JavascriptInterface
        public void onReady(String json) {
            pageReady = true;
            runOnUi(new Runnable() {
                public void run() {
                    pushData();
                }
            });
        }
    }

    private static JSONObject parse(String json) {
        try {
            return new JSONObject(json == null ? "" : json);
        } catch (Exception e) {
            return null;
        }
    }

    private void runOnUi(Runnable action) {
        if (!finished && root != null) {
            root.post(action);
        }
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
        if (!pageShown && loading != null && loading.getVisibility() == View.VISIBLE
                && loadingButtons.getChildCount() == 0
                && event.getKeyCode() != KeyEvent.KEYCODE_BACK) {
            // the catalogue is still loading: there is nothing to focus or to press
            return true;
        }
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
        if (web == null || !pageShown) {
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
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.resumeTimers();
            web.onResume();
            if (pageShown) {
                web.requestFocus();
            }
        }
        Ui.immersive(getWindow());
        if (pageShown) {
            syncFromNative();
            root.removeCallbacks(epgRefresh);
            root.postDelayed(epgRefresh, EPG_REFRESH_MS);
        }
    }

    @Override
    protected void onPause() {
        root.removeCallbacks(epgRefresh);
        if (web != null) {
            web.onPause();
            web.pauseTimers();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        finished = true;
        root.removeCallbacks(epgRefresh);
        root.removeCallbacks(syncHistory);
        root.removeCallbacks(flushPatches);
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
        if (loading != null) {
            loading.setVisibility(View.GONE);
        }
        TextView message = new TextView(this);
        message.setText(text + "\n\nPressione Voltar para sair.");
        message.setTextColor(android.graphics.Color.WHITE);
        message.setTextSize(18f);
        message.setGravity(Gravity.CENTER);
        message.setPadding(48, 48, 48, 48);
        root.addView(message, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));
    }

    // ------------------------------------------------------------------ small helpers

    /** One entry of the hero ranking. */
    private static final class Featured {
        final String key;
        final long added;
        final String image;

        Featured(String key, long added, String image) {
            this.key = key;
            this.added = added;
            this.image = image == null ? "" : image;
        }
    }

    /** The ids to send: first the ones that must be there, then the list in the server order. */
    private static List<Integer> pickIds(List<Integer> order, Set<Integer> priority, int max) {
        List<Integer> out = new ArrayList<Integer>();
        Set<Integer> seen = new HashSet<Integer>();
        if (priority != null) {
            for (Integer id : order) {
                if (priority.contains(id) && seen.add(id)) {
                    out.add(id);
                    if (out.size() >= max) {
                        return out;
                    }
                }
            }
        }
        for (Integer id : order) {
            if (seen.add(id)) {
                out.add(id);
                if (out.size() >= max) {
                    break;
                }
            }
        }
        return out;
    }

    /** The best rated movies ("Em alta" in the page). */
    private List<String> bestRated(List<Integer> ids, int limit) {
        List<Integer> sorted = new ArrayList<Integer>(ids);
        final Map<Integer, Double> rating = new HashMap<Integer, Double>();
        for (Integer id : ids) {
            rating.put(id, parseDouble(movieById.get(id).rating, 0));
        }
        Collections.sort(sorted, new Comparator<Integer>() {
            public int compare(Integer a, Integer b) {
                double x = rating.get(a).doubleValue();
                double y = rating.get(b).doubleValue();
                return x > y ? -1 : (x < y ? 1 : 0);
            }
        });
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < sorted.size() && out.size() < limit; i++) {
            out.add("m" + sorted.get(i));
        }
        return out;
    }

    /** The most recent movies and series ("Lançamentos" in the page). */
    private List<String> newest(List<Integer> movieIds, List<Integer> seriesIds, int limit) {
        List<Featured> pool = new ArrayList<Featured>();
        for (Integer id : movieIds) {
            pool.add(new Featured("m" + id, movieById.get(id).added, ""));
        }
        for (Integer id : seriesIds) {
            pool.add(new Featured("s" + id, seriesById.get(id).added, ""));
        }
        Collections.sort(pool, new Comparator<Featured>() {
            public int compare(Featured a, Featured b) {
                return a.added > b.added ? -1 : (a.added < b.added ? 1 : 0);
            }
        });
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < pool.size() && out.size() < limit; i++) {
            out.add(pool.get(i).key);
        }
        return out;
    }

    /** Movies and series are filtered by the name of their category, so id and name are the same. */
    private static JSONArray nameCategories(Map<String, String> names) {
        JSONArray out = new JSONArray();
        Set<String> seen = new HashSet<String>();
        for (String name : names.values()) {
            if (name == null || name.length() == 0 || !seen.add(name)) {
                continue;
            }
            JSONArray pair = new JSONArray();
            pair.put(name);
            pair.put(name);
            out.put(pair);
        }
        return out;
    }

    /** Channels are filtered by the id of their category. */
    private static JSONArray idCategories(Map<String, String> names) {
        JSONArray out = new JSONArray();
        for (Map.Entry<String, String> entry : names.entrySet()) {
            JSONArray pair = new JSONArray();
            pair.put(entry.getKey());
            pair.put(entry.getValue() == null ? "" : entry.getValue());
            out.put(pair);
        }
        return out;
    }

    /** The category of the item first (the page filters by it), then the genres of the panel. */
    private static JSONArray genres(String categoryName, String genre) {
        JSONArray out = new JSONArray();
        List<String> names = new ArrayList<String>();
        if (categoryName != null && categoryName.length() > 0) {
            names.add(categoryName);
        }
        if (genre != null) {
            String[] parts = genre.split("[,/;|]");
            for (int i = 0; i < parts.length; i++) {
                String name = parts[i].trim();
                if (name.length() > 0 && !names.contains(name)) {
                    names.add(name);
                }
            }
        }
        for (int i = 0; i < names.size(); i++) {
            out.put(names.get(i));
        }
        return out;
    }

    /** "16+" / "16" -> "16"; "L" / "Livre" -> "L"; anything else is unknown. */
    private static String ageLabel(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return "";
        }
        String digits = s.replaceAll("[^0-9]", "");
        if (digits.length() > 0 && digits.length() <= 2) {
            return digits;
        }
        String folded = Texts.fold(s);
        return "l".equals(folded) || folded.contains("livre") ? "L" : "";
    }

    /** Days since the server added the item, or -1 when it did not say. */
    private static long daysSince(long addedSeconds, long nowSeconds) {
        if (addedSeconds <= 0) {
            return -1L;
        }
        return Math.max(0L, (nowSeconds - addedSeconds) / 86400L);
    }

    /** "01:58:00" or "118 min" -> seconds; 0 when unknown. */
    private static long parseDurationSeconds(String raw) {
        if (raw == null) {
            return 0L;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return 0L;
        }
        try {
            if (s.indexOf(':') >= 0) {
                String[] parts = s.split(":");
                long total = 0L;
                for (int i = 0; i < parts.length; i++) {
                    total = total * 60L + Long.parseLong(parts[i].trim());
                }
                return total;
            }
            String digits = s.replaceAll("[^0-9]", "");
            return digits.length() == 0 ? 0L : Long.parseLong(digits) * 60L;
        } catch (Exception e) {
            return 0L;
        }
    }

    /** "l:12" / "m:12" / "s:12" -> "c12" / "m12" / "s12". */
    private static String pageKey(String nativeKey) {
        if (nativeKey == null) {
            return null;
        }
        int colon = nativeKey.indexOf(':');
        if (colon <= 0 || colon == nativeKey.length() - 1) {
            return null;
        }
        String type = nativeKey.substring(0, colon);
        String id = nativeKey.substring(colon + 1);
        if ("l".equals(type)) {
            return "c" + id;
        }
        if ("m".equals(type) || "s".equals(type)) {
            return type + id;
        }
        return null;
    }

    /** "c12" / "m12" / "s12" -> "l:12" / "m:12" / "s:12". */
    private static String nativeKey(String pageKey) {
        if (pageKey == null || pageKey.length() < 2) {
            return null;
        }
        char type = pageKey.charAt(0);
        String id = pageKey.substring(1);
        if (type == 'c') {
            return "l:" + id;
        }
        if (type == 'm' || type == 's') {
            return type + ":" + id;
        }
        return null;
    }

    private boolean known(String pageKey) {
        int id = idOf(pageKey);
        if (id == 0 || pageKey.length() < 2) {
            return false;
        }
        char type = pageKey.charAt(0);
        return type == 'c' ? liveById.containsKey(id)
                : (type == 'm' ? movieById.containsKey(id)
                : (type == 's' && seriesById.containsKey(id)));
    }

    private static int idOf(String pageKey) {
        if (pageKey == null || pageKey.length() < 2) {
            return 0;
        }
        return parseInt(pageKey.substring(1), 0);
    }

    private static int parseInt(String s, int fallback) {
        if (s == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double parseDouble(String s, double fallback) {
        if (s == null) {
            return fallback;
        }
        try {
            double d = Double.parseDouble(s.trim().replace(',', '.'));
            return Double.isNaN(d) || Double.isInfinite(d) ? fallback : d;
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Makes a JSON text safe to embed in a script evaluated by the WebView. */
    private static String safe(String json) {
        return json.replace("<", "\\u003c").replace(">", "\\u003e")
                .replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
    }
}

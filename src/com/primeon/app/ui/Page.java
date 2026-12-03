package com.primeon.app.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** Base class for the sections shown inside {@link HomeActivity}. */
public abstract class Page extends FrameLayout {

    protected final HomeActivity home;
    private View statusView;

    public Page(HomeActivity home) {
        super(home);
        this.home = home;
        setBackgroundColor(Ui.BG);
    }

    /** The frame that holds the page content; status overlays are added on top of it. */
    protected abstract FrameLayout body();

    public abstract void onShow();

    public void onHide() {
    }

    /** Return true when the page consumed the back action. */
    public boolean onBack() {
        return false;
    }

    /** Called when the active profile changed; the page must drop its data. */
    public void onProfileChanged() {
    }

    protected void setLoading(boolean loading) {
        clearStatus();
        if (loading) {
            statusView = Status.loading(home);
            body().addView(statusView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    protected void setError(String message, View.OnClickListener retry) {
        clearStatus();
        statusView = Status.error(home, message, retry);
        body().addView(statusView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    protected void setMessage(String message) {
        clearStatus();
        statusView = Status.message(home, message);
        body().addView(statusView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    protected void clearStatus() {
        if (statusView != null) {
            body().removeView(statusView);
            statusView = null;
        }
    }

    protected void toast(String message) {
        home.toast(message);
    }
}

package com.primeon.app.ui;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Shared plumbing: 16:9 letterboxed content, immersive full screen, toasts and a small
 * focus-friendly dialog overlay (works with touch and with a TV remote).
 */
public abstract class BaseActivity extends Activity {

    protected FrameLayout root;
    private FrameLayout overlay;
    private Toast toast;

    protected void setupContent(View content) {
        Ui.init(this);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(AspectLayout.wrap(this, root));
        Ui.immersive(getWindow());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            Ui.immersive(getWindow());
        }
    }

    public void toast(String message) {
        if (message == null || message.length() == 0) {
            return;
        }
        if (toast != null) {
            toast.cancel();
        }
        toast = Toast.makeText(this, message, Toast.LENGTH_LONG);
        toast.show();
    }

    /** Two-button dialog. {@code onPositive} may be null (the dialog is then informational). */
    public void showDialog(String title, String message, String positive, String negative,
                           final View.OnClickListener onPositive) {
        dismissDialog();
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xC0000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setFocusableInTouchMode(true);

        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.shape(Ui.PANEL_SOFT, 10, Ui.DIVIDER, 1));
        panel.setPadding(Ui.px(18), Ui.px(16), Ui.px(18), Ui.px(14));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(Ui.px(400),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.CENTER;
        overlay.addView(panel, panelParams);

        TextView titleView = Ui.label(this, title, 15, Ui.TEXT, true);
        panel.addView(titleView, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView messageView = Ui.label(this, message, 12, Ui.TEXT_DIM, false);
        messageView.setLineSpacing(Ui.px(2), 1f);
        Ui.ellipsize(messageView, 9);
        LinearLayout.LayoutParams messageParams = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = Ui.px(8);
        panel.addView(messageView, messageParams);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.END);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsParams.topMargin = Ui.px(14);
        panel.addView(buttons, buttonsParams);

        if (negative != null) {
            TextView cancel = Ui.button(this, negative, 0xFF3A3A44, new View.OnClickListener() {
                public void onClick(View v) {
                    dismissDialog();
                }
            });
            LinearLayout.LayoutParams cp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = Ui.px(8);
            buttons.addView(cancel, cp);
        }
        TextView confirm = Ui.button(this, positive, Ui.ACCENT, new View.OnClickListener() {
            public void onClick(View v) {
                dismissDialog();
                if (onPositive != null) {
                    onPositive.onClick(v);
                }
            }
        });
        buttons.addView(confirm, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        confirm.requestFocus();
    }

    public boolean dismissDialog() {
        if (overlay == null) {
            return false;
        }
        root.removeView(overlay);
        overlay = null;
        return true;
    }

    public boolean hasDialog() {
        return overlay != null;
    }

    @Override
    public void onBackPressed() {
        if (dismissDialog()) {
            return;
        }
        onBack();
    }

    /** Called when the back key is pressed and no dialog is open. */
    protected void onBack() {
        finish();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (overlay != null && event.getKeyCode() == KeyEvent.KEYCODE_BACK
                && event.getAction() == KeyEvent.ACTION_UP) {
            dismissDialog();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    protected static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}

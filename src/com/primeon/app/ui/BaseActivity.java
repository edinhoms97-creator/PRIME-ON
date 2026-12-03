package com.primeon.app.ui;

import android.app.Activity;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Shared plumbing: 16:9 letterboxed content, immersive full screen, toasts and small
 * focus-friendly overlays (dialog and menu) that work with touch and with a TV remote.
 * Every overlay follows the black / white / gray palette.
 */
public abstract class BaseActivity extends Activity {

    public interface MenuCallback {
        void onSelect(int index);
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    protected FrameLayout root;
    private FrameLayout overlay;
    private Toast toast;

    protected void setupContent(View content) {
        Ui.init(this);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));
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

    private FrameLayout newOverlay() {
        dismissDialog();
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xB0000000);
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setFocusableInTouchMode(true);
        return overlay;
    }

    /** Two-button dialog. {@code onPositive} may be null (the dialog is then informational). */
    public void showDialog(String title, String message, String positive, String negative,
                           final View.OnClickListener onPositive) {
        FrameLayout box = newOverlay();
        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.shape(0xFF101010, 8, Ui.LINE, 1));
        panel.setPadding(Ui.px(18), Ui.px(16), Ui.px(18), Ui.px(14));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(Ui.px(400), WRAP);
        panelParams.gravity = Gravity.CENTER;
        box.addView(panel, panelParams);

        TextView titleView = Ui.label(this, title, 14, Ui.TEXT, true);
        panel.addView(titleView, Ui.lp(MATCH, WRAP));

        TextView messageView = Ui.label(this, message, 10.5f, Ui.TEXT_DIM, false);
        messageView.setLineSpacing(Ui.px(2), 1f);
        Ui.ellipsize(messageView, 9);
        LinearLayout.LayoutParams messageParams = Ui.lp(MATCH, WRAP);
        messageParams.topMargin = Ui.px(8);
        panel.addView(messageView, messageParams);

        LinearLayout buttons = Ui.row(this);
        buttons.setGravity(Gravity.END);
        LinearLayout.LayoutParams buttonsParams = Ui.lp(MATCH, WRAP);
        buttonsParams.topMargin = Ui.px(14);
        panel.addView(buttons, buttonsParams);

        if (negative != null) {
            FrameLayout cancel = Ui.button(this, negative, false, new View.OnClickListener() {
                public void onClick(View v) {
                    dismissDialog();
                }
            });
            LinearLayout.LayoutParams cp = Ui.lp(WRAP, Ui.px(24));
            cp.rightMargin = Ui.px(8);
            buttons.addView(cancel, cp);
        }
        final FrameLayout confirm = Ui.button(this, positive, true, new View.OnClickListener() {
            public void onClick(View v) {
                dismissDialog();
                if (onPositive != null) {
                    onPositive.onClick(v);
                }
            }
        });
        buttons.addView(confirm, Ui.lp(WRAP, Ui.px(24)));

        root.addView(box, new FrameLayout.LayoutParams(MATCH, MATCH));
        confirm.requestFocus();
    }

    /** Single-choice list overlay (D-pad and touch friendly). */
    public void showMenu(String title, final String[] items, int selected, final MenuCallback cb) {
        FrameLayout box = newOverlay();
        LinearLayout panel = Ui.column(this);
        panel.setBackground(Ui.shape(0xFF101010, 6, Ui.LINE, 1));
        panel.setPadding(Ui.px(8), Ui.px(10), Ui.px(8), Ui.px(10));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(Ui.px(250), WRAP);
        panelParams.gravity = Gravity.CENTER;
        box.addView(panel, panelParams);

        TextView titleView = Ui.caps(this, title, 9f, Ui.TEXT_DIM, true, 0.1f);
        LinearLayout.LayoutParams titleParams = Ui.lp(MATCH, WRAP);
        titleParams.bottomMargin = Ui.px(6);
        panel.addView(titleView, titleParams);

        FrameLayout focusRow = null;
        FrameLayout firstRow = null;
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            FrameLayout row = Ui.optionRow(this, items[i], i == selected, new View.OnClickListener() {
                public void onClick(View v) {
                    dismissDialog();
                    if (cb != null) {
                        cb.onSelect(index);
                    }
                }
            });
            panel.addView(row, Ui.lp(MATCH, Ui.px(25)));
            if (firstRow == null) {
                firstRow = row;
            }
            if (i == selected) {
                focusRow = row;
            }
        }

        root.addView(box, new FrameLayout.LayoutParams(MATCH, MATCH));
        FrameLayout target = focusRow == null ? firstRow : focusRow;
        if (target != null) {
            target.requestFocus();
        }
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
}

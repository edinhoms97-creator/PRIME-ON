package com.primeon.app;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import com.primeon.app.ui.HomeActivity;

/**
 * Application entry point.
 * <p>
 * It installs a last-resort handler for unexpected errors on the main thread: instead of
 * closing the app, the error is logged, the task is restarted on the home screen with a
 * short message and the main loop keeps running. The player handles its own errors (see
 * {@code PlayerActivity}) and the pages guard their callbacks; this net only covers what
 * escapes every other guard, and it gives up after a few errors in a row so a real loop of
 * failures still ends with the normal system report.
 */
public class PrimeOnApp extends Application {

    private static final String TAG = "PrimeOn";
    private static final long WINDOW_MS = 60000L;
    private static final int MAX_RECOVERIES = 3;

    private static PrimeOnApp instance;
    private static int recoveries;
    private static long windowStart;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread thread, Throwable error) {
                if (thread != Looper.getMainLooper().getThread() || !recover(error)) {
                    if (previous != null) {
                        previous.uncaughtException(thread, error);
                    } else {
                        android.os.Process.killProcess(android.os.Process.myPid());
                        System.exit(10);
                    }
                }
            }
        });
    }

    /** @return true when the app could be kept alive */
    private static boolean recover(Throwable error) {
        long now = System.currentTimeMillis();
        if (now - windowStart > WINDOW_MS) {
            windowStart = now;
            recoveries = 0;
        }
        if (++recoveries > MAX_RECOVERIES) {
            return false;
        }
        try {
            Log.e(TAG, "erro inesperado", error);
            Context context = instance;
            if (context != null) {
                Intent intent = new Intent(context, HomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                context.startActivity(intent);
                Toast.makeText(context, "Ocorreu um erro inesperado. Voltando para a tela inicial.",
                        Toast.LENGTH_LONG).show();
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                // the loop stopped when the error escaped: run it again so the app stays alive
                Looper.loop();
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}

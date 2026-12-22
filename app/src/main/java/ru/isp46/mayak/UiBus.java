package ru.isp46.mayak;

import android.os.Handler;
import android.os.Looper;

/** Мост от службы опроса к открытому окну (без AndroidX и без сторонних библиотек). */
public final class UiBus {

    public interface Listener {
        void onIncoming(String projectId, String title, String text);

        void onContext(String projectId, int percent);

        void onStats(String projectId);
    }

    private static volatile Listener listener;

    private UiBus() {
    }

    public static void set(Listener value) {
        listener = value;
    }

    public static void emitMessage(String projectId, String title, String text) {
        Listener target = listener;
        if (target == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> target.onIncoming(projectId, title, text));
    }

    public static void emitContext(String projectId, int percent) {
        Listener target = listener;
        if (target == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> target.onContext(projectId, percent));
    }

    public static void emitStats(String projectId) {
        Listener target = listener;
        if (target == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> target.onStats(projectId));
    }
}

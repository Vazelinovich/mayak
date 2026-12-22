package ru.isp46.mayak;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;

/** Светлая и тёмная темы приложения. */
public final class Theme {

    public static final String KEY = "theme";
    public static final String SYSTEM = "system";
    public static final String LIGHT = "light";
    public static final String DARK = "dark";

    public static int BG;
    public static int CARD;
    public static int TEXT;
    public static int MUTED;
    public static int PRIMARY;
    public static boolean dark;

    private Theme() {
    }

    public static String mode(Context context) {
        String value = Prefs.of(context).getString(KEY, SYSTEM);
        if (LIGHT.equals(value) || DARK.equals(value)) {
            return value;
        }
        return SYSTEM;
    }

    public static boolean isDark(Context context) {
        String mode = mode(context);
        if (DARK.equals(mode)) {
            return true;
        }
        if (LIGHT.equals(mode)) {
            return false;
        }
        int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Пересчитывает палитру под текущий режим и обновляет цвета главного окна. */
    public static void apply(Context context) {
        dark = isDark(context);
        if (dark) {
            BG = Color.parseColor("#14162B");
            CARD = Color.parseColor("#1F2340");
            TEXT = Color.parseColor("#ECEEF8");
            MUTED = Color.parseColor("#9AA1BE");
            PRIMARY = Color.parseColor("#8E9BFF");
        } else {
            BG = Color.parseColor("#F3F4FB");
            CARD = Color.WHITE;
            TEXT = Color.parseColor("#23283D");
            MUTED = Color.parseColor("#7A819B");
            PRIMARY = Color.parseColor("#4657C9");
        }
        MainActivity.BG = BG;
        MainActivity.CARD = CARD;
        MainActivity.TEXT = TEXT;
        MainActivity.MUTED = MUTED;
        MainActivity.PRIMARY = PRIMARY;
    }
}

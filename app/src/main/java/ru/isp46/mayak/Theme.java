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
        String value = Prefs.of(context).getString(KEY, DARK);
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
            BG = Color.parseColor("#17181C");
            CARD = Color.parseColor("#23252B");
            TEXT = Color.parseColor("#ECECF1");
            MUTED = Color.parseColor("#9AA0AE");
            PRIMARY = Color.parseColor("#6E8BFF");
        } else {
            BG = Color.parseColor("#F6F7FA");
            CARD = Color.WHITE;
            TEXT = Color.parseColor("#1B1D22");
            MUTED = Color.parseColor("#7F8595");
            PRIMARY = Color.parseColor("#4F6BEA");
        }
        MainActivity.BG = BG;
        MainActivity.CARD = CARD;
        MainActivity.TEXT = TEXT;
        MainActivity.MUTED = MUTED;
        MainActivity.PRIMARY = PRIMARY;
    }
}

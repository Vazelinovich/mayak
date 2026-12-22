package ru.isp46.mayak;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** Переключение языка интерфейса: русский / English. */
public final class Loc {

    public static final String RU = "ru";
    public static final String EN = "en";

    private Loc() {
    }

    public static String lang(Context context) {
        String value = Prefs.of(context).getString(Prefs.KEY_LANG, RU);
        return EN.equals(value) ? EN : RU;
    }

    public static boolean isEn(Context context) {
        return EN.equals(lang(context));
    }

    /** Короткая строка: t(ctx, "по-русски", "in English"). */
    public static String t(Context context, String ru, String en) {
        return isEn(context) ? en : ru;
    }

    public static void apply(Context context) {
        Locale locale = new Locale(lang(context));
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(locale);
        context.getResources().updateConfiguration(configuration, context.getResources().getDisplayMetrics());
    }
}

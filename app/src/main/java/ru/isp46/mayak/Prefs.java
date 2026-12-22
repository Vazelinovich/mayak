package ru.isp46.mayak;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Общие настройки «Маяка». */
public final class Prefs {

    public static final String FILE = "mayak";
    public static final String KEY_LISTEN = "listen";
    public static final String KEY_LANG = "lang";
    public static final String DEFAULT_SERVER = "https://ntfy.sh";

    private Prefs() {
    }

    public static SharedPreferences of(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Метка времени последнего прочитанного сообщения в канале. */
    public static long since(Context context, String topic) {
        return of(context).getLong("since_" + topic, 0L);
    }

    public static void setSince(Context context, String topic, long value) {
        of(context).edit().putLong("since_" + topic, value).apply();
    }

    /** Уже показанные идентификаторы, чтобы одно сообщение не всплывало дважды. */
    public static Set<String> seen(Context context, String topic) {
        Set<String> stored = of(context).getStringSet("seen_" + topic, null);
        return stored == null ? new HashSet<String>() : new HashSet<>(stored);
    }

    public static void setSeen(Context context, String topic, Set<String> ids) {
        of(context).edit().putStringSet("seen_" + topic, new HashSet<>(ids)).apply();
    }
}

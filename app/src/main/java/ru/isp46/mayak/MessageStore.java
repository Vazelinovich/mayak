package ru.isp46.mayak;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Последние сообщения по каждому маяку: журнал переживает перезапуск приложения. */
public final class MessageStore {

    public static final class Item {
        public final String title;
        public final String text;
        public final long time;

        public Item(String title, String text, long time) {
            this.title = title;
            this.text = text;
            this.time = time;
        }
    }

    private static final int LIMIT = 60;

    private MessageStore() {
    }

    public static synchronized void add(Context context, String key, String title, String text, long time) {
        List<Item> list = load(context, key);
        list.add(new Item(title, text, time));
        while (list.size() > LIMIT) {
            list.remove(0);
        }
        save(context, key, list);
    }

    public static synchronized List<Item> get(Context context, String key) {
        return load(context, key);
    }

    public static synchronized void clear(Context context, String key) {
        Prefs.of(context).edit().remove("msgs_" + key).apply();
    }

    private static List<Item> load(Context context, String key) {
        List<Item> list = new ArrayList<>();
        String raw = Prefs.of(context).getString("msgs_" + key, "");
        if (raw.isEmpty()) {
            return list;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                list.add(new Item(item.optString("t", ""), item.optString("x", ""), item.optLong("tm", 0L)));
            }
        } catch (Exception ignored) {
            // битые данные просто игнорируем - журнал начнётся заново
        }
        return list;
    }

    private static void save(Context context, String key, List<Item> list) {
        JSONArray array = new JSONArray();
        for (Item item : list) {
            JSONObject json = new JSONObject();
            try {
                json.put("t", item.title);
                json.put("x", item.text);
                json.put("tm", item.time);
            } catch (Exception ignored) {
                continue;
            }
            array.put(json);
        }
        Prefs.of(context).edit().putString("msgs_" + key, array.toString()).apply();
    }
}

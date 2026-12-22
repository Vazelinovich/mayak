package ru.isp46.mayak;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Последние сообщения по каждому маяку — чтобы журнал в окне жил до перезапуска приложения. */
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

    private static final Map<String, List<Item>> DATA = new HashMap<>();

    private MessageStore() {
    }

    public static synchronized void add(String key, String title, String text, long time) {
        List<Item> list = DATA.get(key);
        if (list == null) {
            list = new ArrayList<>();
            DATA.put(key, list);
        }
        list.add(new Item(title, text, time));
        while (list.size() > 80) {
            list.remove(0);
        }
    }

    public static synchronized List<Item> get(String key) {
        List<Item> list = DATA.get(key);
        return list == null ? new ArrayList<Item>() : new ArrayList<>(list);
    }

    public static synchronized void clear(String key) {
        DATA.remove(key);
    }
}

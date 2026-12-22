package ru.isp46.mayak;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Список маяков в SharedPreferences (JSON-массив). */
public final class Projects {

    private static final String KEY = "projects";

    private Projects() {
    }

    public static List<Project> load(Context context) {
        List<Project> result = new ArrayList<>();
        String raw = Prefs.of(context).getString(KEY, "");
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject json = array.optJSONObject(i);
                if (json != null) {
                    result.add(Project.fromJson(json));
                }
            }
        } catch (Exception ignored) {
            // битый список — начинаем с пустого
        }
        return result;
    }

    public static void save(Context context, List<Project> projects) {
        JSONArray array = new JSONArray();
        for (Project project : projects) {
            array.put(project.toJson());
        }
        Prefs.of(context).edit().putString(KEY, array.toString()).apply();
    }

    public static Project find(Context context, String id) {
        for (Project project : load(context)) {
            if (project.id.equals(id)) {
                return project;
            }
        }
        return null;
    }

    public static void upsert(Context context, Project project) {
        List<Project> all = load(context);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(project.id)) {
                all.set(i, project);
                save(context, all);
                return;
            }
        }
        all.add(project);
        save(context, all);
    }

    public static void remove(Context context, String id) {
        List<Project> all = load(context);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).id.equals(id)) {
                all.remove(i);
            }
        }
        save(context, all);
    }
}

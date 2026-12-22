package ru.isp46.mayak;

import org.json.JSONObject;

/** Один проект, за которым следит «Маяк». */
public final class Project {

    public String id = "";
    public String name = "Проект";
    public String topic = "";
    public String server = Prefs.DEFAULT_SERVER;

    /** Сколько контекста ещё свободно: -1 — данных пока нет. */
    public int contextPercent = -1;
    public String lastTitle = "";
    public String lastText = "";
    public long lastTime = 0L;

    public static Project create(String name, String code, String server) {
        Project project = new Project();
        project.id = "p" + System.currentTimeMillis();
        project.name = name == null || name.trim().isEmpty() ? "Проект" : name.trim();
        project.topic = channelFromCode(code);
        project.server = NtfyClient.normalizeServer(server);
        return project;
    }

    /** Короткий код, который вводят руками, превращается в имя канала. */
    public static String channelFromCode(String code) {
        String clean = code == null ? "" : code.trim().toLowerCase();
        clean = clean.replaceAll("[^a-z0-9-]+", "");
        if (clean.isEmpty()) {
            clean = "mayak";
        }
        if (!clean.startsWith("mayak-")) {
            clean = "mayak-" + clean;
        }
        return clean;
    }

    public String replyTopic() {
        return topic + "-reply";
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("name", name);
            json.put("topic", topic);
            json.put("server", server);
            json.put("ctx", contextPercent);
            json.put("lt", lastTitle);
            json.put("lx", lastText);
            json.put("ltime", lastTime);
        } catch (Exception ignored) {
            // org.json не умеет падать на простых строках; на всякий случай молчим
        }
        return json;
    }

    public static Project fromJson(JSONObject json) {
        Project project = new Project();
        project.id = json.optString("id", "");
        project.name = json.optString("name", "Проект");
        project.topic = json.optString("topic", "");
        project.server = json.optString("server", Prefs.DEFAULT_SERVER);
        project.contextPercent = json.optInt("ctx", -1);
        project.lastTitle = json.optString("lt", "");
        project.lastText = json.optString("lx", "");
        project.lastTime = json.optLong("ltime", 0L);
        return project;
    }
}

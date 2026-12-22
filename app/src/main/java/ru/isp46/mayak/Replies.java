package ru.isp46.mayak;

import android.content.Context;

import org.json.JSONObject;

/** Отправка запроса нейросети и учёт его id, чтобы показать подтверждение. */
public final class Replies {

    private Replies() {
    }

    /** Отправляет текст в канал ответов и запоминает id сообщения. */
    public static String send(Context context, Project project, String text) throws Exception {
        String body = NtfyClient.post(project.server, project.replyTopic(),
                Loc.t(context, "Запрос от пользователя", "User request"), text, 4);
        String id = "";
        try {
            id = new JSONObject(body).optString("id", "");
        } catch (Exception ignored) {
        }
        project.lastReplyId = id;
        project.replySeen = false;
        Projects.upsert(context, project);
        return id;
    }
}

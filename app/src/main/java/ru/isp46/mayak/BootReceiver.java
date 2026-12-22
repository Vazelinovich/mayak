package ru.isp46.mayak;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Возвращает «Маяк» к работе после перезагрузки телефона, если слушать канал включено. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        if (!Prefs.of(context).getBoolean(Prefs.KEY_LISTEN, false)) {
            return;
        }
        try {
            PollerService.start(context);
        } catch (Exception ignored) {
            // Android 12+ может запретить запуск службы сразу после загрузки телефона.
            // Ничего не ломаем: служба поднимется, когда пользователь откроет приложение.
        }
    }
}

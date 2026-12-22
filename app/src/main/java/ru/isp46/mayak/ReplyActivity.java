package ru.isp46.mayak;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Окошко поверх экрана: написать запрос нейросети и сразу отправить. */
public class ReplyActivity extends Activity {

    private Project project;
    private EditText input;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Loc.apply(this);
        Theme.apply(this);
        super.onCreate(savedInstanceState);

        String id = getIntent().getStringExtra(MainActivity.EXTRA_ID);
        project = id == null ? null : Projects.find(this, id);
        if (project == null) {
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(20), dp(14), dp(20), dp(10));

        TextView title = new TextView(this);
        title.setText(project.name);
        title.setTextSize(18);
        title.setTextColor(MainActivity.PRIMARY);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText(Loc.t(this, "Напиши запрос - он уйдёт нейросети в этот чат.",
                "Type a request - it will be sent to the AI in this chat."));
        hint.setTextSize(12);
        hint.setTextColor(MainActivity.MUTED);
        hint.setPadding(0, dp(4), 0, dp(8));
        root.addView(hint);

        input = new EditText(this);
        input.setHint(Loc.t(this, "Например: покажи, что готово", "For example: what is done?"));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        root.addView(input);

        status = new TextView(this);
        status.setTextSize(12);
        status.setTextColor(MainActivity.MUTED);
        status.setPadding(0, dp(6), 0, dp(6));
        root.addView(status);

        TextView send = new TextView(this);
        send.setText(Loc.t(this, "Отправить нейросети", "Send to the AI"));
        send.setTextColor(Color.WHITE);
        send.setTextSize(15);
        send.setTypeface(null, Typeface.BOLD);
        send.setGravity(Gravity.CENTER);
        send.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(MainActivity.PRIMARY);
        bg.setCornerRadius(dp(14));
        send.setBackground(bg);
        send.setOnClickListener(v -> sendNow());
        root.addView(send, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    private void sendNow() {
        final String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            status.setText(Loc.t(this, "Пустое сообщение", "Empty message"));
            return;
        }
        status.setText(Loc.t(this, "отправляю…", "sending…"));
        new Thread(() -> {
            try {
                Replies.send(this, project, text);
                runOnUiThread(() -> {
                    Toast.makeText(this, Loc.t(this, "Отправлено нейросети", "Sent to the AI"),
                            Toast.LENGTH_SHORT).show();
                    finish();
                });
            } catch (Exception error) {
                runOnUiThread(() -> status.setText(
                        Loc.t(this, "не отправлено: ", "not sent: ") + error.getMessage()));
            }
        }, "mayak-reply-dialog").start();
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }
}

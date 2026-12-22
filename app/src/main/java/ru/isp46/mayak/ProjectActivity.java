package ru.isp46.mayak;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Date;
import java.util.List;

/** Один маяк: журнал сообщений, остаток контекста и ответ агенту. */
public class ProjectActivity extends Activity implements UiBus.Listener {

    private Project project;

    private TextView statusView;
    private TextView journalView;
    private TextView contextText;
    private ProgressBar contextBar;
    private EditText replyInput;
    private ScrollView journalScroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String id = getIntent().getStringExtra(MainActivity.EXTRA_ID);
        project = id == null ? null : Projects.find(this, id);
        if (project == null) {
            Toast.makeText(this, "Маяк не найден", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setContentView(buildUi());
        setTitle("Маяк");
        renderJournal();
        updateContext(project.contextPercent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        UiBus.set(this);
        renderJournal();
    }

    @Override
    protected void onPause() {
        UiBus.set(null);
        super.onPause();
    }

    // ---------- интерфейс ----------

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(246, 248, 252));
        root.setPadding(dp(16), dp(12), dp(16), dp(10));

        TextView name = new TextView(this);
        name.setText(project.name);
        name.setTextSize(20);
        name.setTypeface(null, Typeface.BOLD);
        root.addView(name, fullWrap());

        TextView code = new TextView(this);
        code.setText("код маяка: " + project.topic);
        code.setTextSize(12);
        code.setTextColor(Color.rgb(96, 108, 124));
        code.setPadding(0, dp(2), 0, dp(10));
        root.addView(code, fullWrap());

        contextText = new TextView(this);
        contextText.setTextSize(12);
        contextText.setTextColor(Color.rgb(58, 72, 90));
        root.addView(contextText, fullWrap());

        contextBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        contextBar.setMax(100);
        LinearLayout.LayoutParams barParams = fullWrap();
        barParams.height = dp(8);
        barParams.topMargin = dp(4);
        barParams.bottomMargin = dp(10);
        root.addView(contextBar, barParams);

        journalView = new TextView(this);
        journalView.setTextSize(13);
        journalView.setTextIsSelectable(true);
        journalView.setPadding(dp(10), dp(10), dp(10), dp(10));
        journalView.setBackgroundColor(Color.WHITE);

        journalScroll = new ScrollView(this);
        journalScroll.addView(journalView);
        LinearLayout.LayoutParams journalParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        journalParams.bottomMargin = dp(10);
        root.addView(journalScroll, journalParams);

        statusView = new TextView(this);
        statusView.setTextSize(11);
        statusView.setTextColor(Color.rgb(96, 108, 124));
        LinearLayout.LayoutParams statusParams = fullWrap();
        statusParams.bottomMargin = dp(6);
        root.addView(statusView, statusParams);

        replyInput = new EditText(this);
        replyInput.setHint("Ответ агенту");
        replyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(replyInput, fullWrap());

        Button replyBtn = new Button(this);
        replyBtn.setText("Отправить ответ");
        replyBtn.setAllCaps(false);
        root.addView(replyBtn, fullWrap());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button checkBtn = button("Проверить");
        Button copyBtn = button("Код");
        Button deleteBtn = button("Убрать");
        row.addView(checkBtn, weightParams());
        row.addView(copyBtn, weightParams());
        row.addView(deleteBtn, weightParams());
        root.addView(row, fullWrap());

        replyBtn.setOnClickListener(v -> sendReply());
        checkBtn.setOnClickListener(v -> checkChannel());
        copyBtn.setOnClickListener(v -> copyCode());
        deleteBtn.setOnClickListener(v -> confirmDelete());

        return root;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(13);
        return button;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private LinearLayout.LayoutParams fullWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weightParams() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.rightMargin = dp(6);
        return params;
    }

    // ---------- данные ----------

    private void renderJournal() {
        List<MessageStore.Item> items = MessageStore.get(project.topic);
        StringBuilder builder = new StringBuilder();
        if (items.isEmpty()) {
            builder.append("Здесь появятся задачи, вопросы и сообщения об ошибках.\n");
            builder.append("Отвечать можно полем ниже — ответ увидит агент.\n");
        }
        for (MessageStore.Item item : items) {
            builder.append(DateFormat.format("dd.MM HH:mm", new Date(item.time)))
                    .append("  ")
                    .append(item.title)
                    .append(": ")
                    .append(item.text)
                    .append('\n');
        }
        journalView.setText(builder.toString());
        scrollToBottom();
    }

    private void appendLine(String title, String text) {
        String line = DateFormat.format("HH:mm:ss", new Date()).toString() + "  " + title + ": " + text + "\n";
        journalView.append(line);
        scrollToBottom();
        statusView.setText("новое сообщение");
    }

    private void scrollToBottom() {
        journalScroll.post(() -> journalScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void updateContext(int percent) {
        if (percent < 0) {
            contextText.setText("Контекст: пока нет данных");
            contextBar.setProgress(0);
            return;
        }
        int value = Math.max(0, Math.min(100, percent));
        contextBar.setProgress(value);
        contextText.setText("Контекст: " + value + "% (свободно " + (100 - value) + "%)");
    }

    // ---------- действия ----------

    private void sendReply() {
        final String text = replyInput.getText().toString().trim();
        if (text.isEmpty()) {
            toast("Пустой ответ");
            return;
        }
        replyInput.setText("");
        statusView.setText("отправляю ответ…");
        new Thread(() -> {
            try {
                NtfyClient.post(project.server, project.replyTopic(), "Ответ по проекту " + project.name, text, 4);
                runOnUiThread(() -> {
                    statusView.setText("ответ отправлен");
                    toast("Ответ отправлен");
                });
            } catch (Exception error) {
                final String message = "не отправлено: " + error.getMessage();
                runOnUiThread(() -> {
                    statusView.setText(message);
                    toast("Ошибка отправки");
                });
            }
        }, "mayak-reply").start();
    }

    private void checkChannel() {
        statusView.setText("проверяю связь…");
        new Thread(() -> {
            try {
                String url = NtfyClient.normalizeServer(project.server) + "/" + project.topic
                        + "/json?poll=1&since=all";
                String body = NtfyClient.get(url, 15000);
                List<NtfyClient.Message> messages = NtfyClient.parse(body);
                final String text = "связь есть, сообщений в канале: " + messages.size();
                runOnUiThread(() -> {
                    statusView.setText(text);
                    toast(text);
                });
            } catch (Exception error) {
                final String text = "нет связи: " + error.getMessage();
                runOnUiThread(() -> {
                    statusView.setText(text);
                    toast(text);
                });
            }
        }, "mayak-check").start();
    }

    private void copyCode() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("mayak-code", project.topic));
            toast("Код скопирован: " + project.topic);
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Убрать маяк?")
                .setMessage("Журнал этого проекта тоже исчезнет.")
                .setPositiveButton("Убрать", (dialog, which) -> {
                    Projects.remove(this, project.id);
                    MessageStore.clear(project.topic);
                    finish();
                })
                .setNegativeButton("Оставить", null)
                .show();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    // ---------- события службы ----------

    @Override
    public void onIncoming(String projectId, String title, String text) {
        if (projectId.equals(project.id)) {
            appendLine(title, text);
        }
    }

    @Override
    public void onContext(String projectId, int percent) {
        if (projectId.equals(project.id)) {
            project.contextPercent = percent;
            updateContext(percent);
        }
    }
}

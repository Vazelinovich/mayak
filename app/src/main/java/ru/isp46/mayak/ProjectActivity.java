package ru.isp46.mayak;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Один маяк: статистика, журнал сообщений и запрос нейросети. */
public class ProjectActivity extends Activity implements UiBus.Listener {

    private Project project;

    private TextView statusView;
    private TextView journalView;
    private TextView contextText;
    private TextView statsLine1;
    private TextView statsLine2;
    private ProgressBar contextBar;
    private EditText replyInput;
    private ScrollView journalScroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Loc.apply(this);
        Theme.apply(this);
        super.onCreate(savedInstanceState);

        String id = getIntent().getStringExtra(MainActivity.EXTRA_ID);
        project = id == null ? null : Projects.find(this, id);
        if (project == null) {
            Toast.makeText(this, "Маяк не найден", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setContentView(buildUi());
        setTitle(Loc.t(this, "Маяк", "Mayak"));
        renderJournal();
        updateContext(project.contextPercent);
        renderStats();
        renderReplyState();
    }

    private void renderReplyState() {
        if (project.lastReplyId == null || project.lastReplyId.isEmpty()) {
            return;
        }
        statusView.setText(project.replySeen
                ? Loc.t(this, "нейросеть увидела запрос", "the AI has seen your request")
                : Loc.t(this, "запрос отправлен, ждём нейросеть…", "request sent, waiting for the AI…"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        UiBus.set(this);
        Project fresh = Projects.find(this, project.id);
        if (fresh != null) {
            project = fresh;
            updateContext(project.contextPercent);
            renderStats();
            renderReplyState();
        }
        renderJournal();
    }

    @Override
    protected void onPause() {
        UiBus.set(null);
        super.onPause();
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    // ---------- интерфейс ----------

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MainActivity.BG);
        root.setPadding(dp(16), dp(12), dp(16), dp(10));

        TextView name = new TextView(this);
        name.setText(project.name);
        name.setTextSize(22);
        name.setTextColor(MainActivity.PRIMARY);
        name.setTypeface(null, Typeface.BOLD);
        root.addView(name, fullWrap());

        TextView code = new TextView(this);
        code.setText(Loc.t(this, "ключ: ", "key: ") + project.topic);
        code.setTextSize(12);
        code.setTextColor(MainActivity.MUTED);
        code.setPadding(0, dp(2), 0, dp(8));
        root.addView(code, fullWrap());

        // карточка статистики
        LinearLayout statsCard = new LinearLayout(this);
        statsCard.setOrientation(LinearLayout.VERTICAL);
        statsCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        statsCard.setBackground(rounded(Color.WHITE, 16));

        contextText = new TextView(this);
        contextText.setTextSize(13);
        contextText.setTextColor(MainActivity.TEXT);
        statsCard.addView(contextText, fullWrap());

        contextBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        contextBar.setMax(100);
        LinearLayout.LayoutParams barParams = fullWrap();
        barParams.height = dp(8);
        barParams.topMargin = dp(4);
        barParams.bottomMargin = dp(6);
        statsCard.addView(contextBar, barParams);

        statsLine1 = new TextView(this);
        statsLine1.setTextSize(12);
        statsLine1.setTextColor(MainActivity.TEXT);
        statsCard.addView(statsLine1, fullWrap());

        statsLine2 = new TextView(this);
        statsLine2.setTextSize(12);
        statsLine2.setTextColor(MainActivity.MUTED);
        statsCard.addView(statsLine2, fullWrap());

        LinearLayout.LayoutParams cardParams = fullWrap();
        cardParams.bottomMargin = dp(10);
        root.addView(statsCard, cardParams);

        journalView = new TextView(this);
        journalView.setTextSize(13);
        journalView.setTextColor(MainActivity.TEXT);
        journalView.setTextIsSelectable(true);
        journalView.setPadding(dp(14), dp(12), dp(14), dp(12));

        journalScroll = new ScrollView(this);
        journalScroll.setBackground(rounded(Color.WHITE, 16));
        journalScroll.addView(journalView);
        LinearLayout.LayoutParams journalParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        journalParams.bottomMargin = dp(8);
        root.addView(journalScroll, journalParams);

        statusView = new TextView(this);
        statusView.setTextSize(11);
        statusView.setTextColor(MainActivity.MUTED);
        LinearLayout.LayoutParams statusParams = fullWrap();
        statusParams.bottomMargin = dp(4);
        root.addView(statusView, statusParams);

        replyInput = new EditText(this);
        replyInput.setHint(Loc.t(this, "Написать нейросети…", "Message the AI…"));
        replyInput.setTextSize(14);
        replyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        replyInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        replyInput.setBackground(rounded(Color.WHITE, 12));
        LinearLayout.LayoutParams replyParams = fullWrap();
        replyParams.bottomMargin = dp(6);
        root.addView(replyInput, replyParams);

        TextView replyBtn = new TextView(this);
        replyBtn.setText(Loc.t(this, "Отправить нейросети", "Send to the AI"));
        replyBtn.setTextColor(Color.WHITE);
        replyBtn.setTextSize(15);
        replyBtn.setTypeface(null, Typeface.BOLD);
        replyBtn.setGravity(Gravity.CENTER);
        replyBtn.setPadding(0, dp(13), 0, dp(13));
        replyBtn.setBackground(rounded(MainActivity.PRIMARY, 14));
        replyBtn.setOnClickListener(v -> sendReply());
        root.addView(replyBtn, fullWrap());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, 0);
        TextView checkBtn = link(Loc.t(this, "Проверить", "Check"));
        TextView copyBtn = link(Loc.t(this, "Ключ", "Key"));
        TextView deleteBtn = link(Loc.t(this, "Убрать", "Remove"));
        row.addView(checkBtn, weightParams());
        row.addView(copyBtn, weightParams());
        row.addView(deleteBtn, weightParams());
        root.addView(row, fullWrap());

        checkBtn.setOnClickListener(v -> checkChannel());
        copyBtn.setOnClickListener(v -> copyCode());
        deleteBtn.setOnClickListener(v -> confirmDelete());

        return root;
    }

    private TextView link(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(13);
        view.setTextColor(MainActivity.MUTED);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, dp(8), 0, dp(8));
        return view;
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
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    // ---------- данные ----------

    private void renderJournal() {
        List<MessageStore.Item> items = MessageStore.get(project.topic);
        StringBuilder builder = new StringBuilder();
        if (items.isEmpty()) {
            builder.append(Loc.t(this,
                    "Здесь появятся задачи, вопросы и сообщения об ошибках.\nНапиши нейросети в поле ниже - сообщение уйдёт как запрос.\n",
                    "Tasks, questions and error reports will appear here.\nType below to send a request to the AI.\n"));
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
        statusView.setText(Loc.t(this, "новое сообщение", "new message"));
    }

    private void scrollToBottom() {
        journalScroll.post(() -> journalScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void updateContext(int percent) {
        if (percent < 0) {
            contextText.setText(Loc.t(this, "Контекст: пока нет данных", "Context: no data yet"));
            contextBar.setProgress(0);
            return;
        }
        int value = Math.max(0, Math.min(100, percent));
        contextBar.setProgress(value);
        contextText.setText(Loc.t(this,
                "Контекст: " + value + "% (свободно " + (100 - value) + "%)",
                "Context: " + value + "% (" + (100 - value) + "% free)"));
    }

    private void renderStats() {
        if (project.turns < 0 && project.steps < 0 && project.tokPerSec < 0) {
            statsLine1.setText(Loc.t(this, "Статистика появится, когда нейросеть её пришлёт",
                    "Stats will appear when the AI sends them"));
            statsLine2.setText("");
            return;
        }
        StringBuilder first = new StringBuilder();
        if (project.turns >= 0) {
            first.append(Loc.t(this, "Ходов: ", "Turns: ")).append(project.turns);
        }
        if (project.steps >= 0) {
            if (first.length() > 0) first.append("  ·  ");
            first.append(Loc.t(this, "Шагов: ", "Steps: ")).append(project.steps);
        }
        if (project.tokPerSec >= 0) {
            if (first.length() > 0) first.append("  ·  ");
            first.append(String.format(Locale.US, "%.0f", project.tokPerSec)).append(Loc.t(this, " ток/с", " tok/s"));
        }
        statsLine1.setText(first.toString());

        StringBuilder second = new StringBuilder();
        if (!project.tokens.isEmpty()) {
            second.append(Loc.t(this, "Токенов: ", "Tokens: ")).append(project.tokens);
        }
        if (project.cachePercent >= 0) {
            if (second.length() > 0) second.append("  ·  ");
            second.append(Loc.t(this, "Кэш: ", "Cache: ")).append(project.cachePercent).append('%');
        }
        statsLine2.setText(second.toString());
    }

    // ---------- действия ----------

    private void sendReply() {
        final String text = replyInput.getText().toString().trim();
        if (text.isEmpty()) {
            toast(Loc.t(this, "Пустое сообщение", "Empty message"));
            return;
        }
        replyInput.setText("");
        statusView.setText(Loc.t(this, "отправляю нейросети…", "sending to the AI…"));
        new Thread(() -> {
            try {
                Replies.send(this, project, text);
                runOnUiThread(() -> {
                    renderReplyState();
                    toast(Loc.t(this, "Отправлено нейросети", "Sent to the AI"));
                });
            } catch (Exception error) {
                final String message = Loc.t(this, "не отправлено: ", "not sent: ") + error.getMessage();
                runOnUiThread(() -> {
                    statusView.setText(message);
                    toast(Loc.t(this, "Ошибка отправки", "Sending failed"));
                });
            }
        }, "mayak-reply").start();
    }

    private void checkChannel() {
        statusView.setText(Loc.t(this, "проверяю связь…", "checking connection…"));
        new Thread(() -> {
            try {
                String url = NtfyClient.normalizeServer(project.server) + "/" + project.topic
                        + "/json?poll=1&since=all";
                String body = NtfyClient.get(url, 15000);
                List<NtfyClient.Message> messages = NtfyClient.parse(body);
                final String text = Loc.t(this, "связь есть, сообщений в канале: ", "connection ok, messages: ")
                        + messages.size();
                runOnUiThread(() -> {
                    statusView.setText(text);
                    toast(text);
                });
            } catch (Exception error) {
                final String text = Loc.t(this, "нет связи: ", "no connection: ") + error.getMessage();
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
            toast(Loc.t(this, "Ключ скопирован: ", "Key copied: ") + project.topic);
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(Loc.t(this, "Убрать маяк?", "Remove Mayak?"))
                .setMessage(Loc.t(this, "Журнал этого проекта тоже исчезнет.", "The journal of this project will be removed too."))
                .setPositiveButton(Loc.t(this, "Убрать", "Remove"), (dialog, which) -> {
                    Projects.remove(this, project.id);
                    MessageStore.clear(project.topic);
                    finish();
                })
                .setNegativeButton(Loc.t(this, "Оставить", "Keep"), null)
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

    @Override
    public void onStats(String projectId) {
        if (projectId.equals(project.id)) {
            Project fresh = Projects.find(this, project.id);
            if (fresh != null) {
                project = fresh;
                updateContext(project.contextPercent);
                renderStats();
                renderReplyState();
            }
        }
    }
}

package ru.isp46.mayak;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Список маяков: за какими проектами следим. */
public class MainActivity extends Activity {

    public static final String EXTRA_ID = "project_id";

    static int BG = Color.parseColor("#F3F4FB");
    static int PRIMARY = Color.parseColor("#4657C9");
    static int TEXT = Color.parseColor("#23283D");
    static int MUTED = Color.parseColor("#7A819B");
    static int CARD = Color.WHITE;

    private final List<Project> projects = new ArrayList<>();
    private final ProjectAdapter adapter = new ProjectAdapter();

    private ListView list;
    private Switch listenSwitch;
    private TextView emptyView;
    private boolean binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Loc.apply(this);
        Theme.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(buildUi());

        binding = true;
        listenSwitch.setChecked(Prefs.of(this).getBoolean(Prefs.KEY_LISTEN, false));
        binding = false;

        if (Prefs.of(this).getBoolean(Prefs.KEY_LISTEN, false)) {
            PollerService.start(this);
        }
        askNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
        UiBus.set(null);
    }

    private void reload() {
        projects.clear();
        projects.addAll(Projects.load(this));
        adapter.notifyDataSetChanged();
        emptyView.setVisibility(projects.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(18), dp(18), dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);

        // круглая кнопка «+» как в DeepSeek
        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextSize(22);
        plus.setTextColor(Color.WHITE);
        plus.setTypeface(null, Typeface.BOLD);
        plus.setGravity(android.view.Gravity.CENTER);
        GradientDrawable plusBg = new GradientDrawable();
        plusBg.setShape(GradientDrawable.OVAL);
        plusBg.setColor(PRIMARY);
        plus.setBackground(plusBg);
        plus.setOnClickListener(v -> addProject());
        LinearLayout.LayoutParams plusParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        plusParams.rightMargin = dp(10);
        header.addView(plus, plusParams);

        TextView title = new TextView(this);
        title.setText("Маяк");
        title.setTextSize(20);
        title.setTextColor(TEXT);
        title.setTypeface(null, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView settings = new TextView(this);
        settings.setText("⚙");
        settings.setTextSize(20);
        settings.setTextColor(MUTED);
        settings.setPadding(dp(12), dp(6), dp(4), dp(6));
        settings.setOnClickListener(v -> openSettings());
        header.addView(settings);
        root.addView(header, fullWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText(Loc.t(this,
                "Следи за любым чатом DeepSeek. Ошибки, вопросы и статистика придут на телефон.",
                "Follow any DeepSeek chat. Errors, questions and stats arrive on your phone."));
        subtitle.setTextSize(13);
        subtitle.setTextColor(MUTED);
        LinearLayout.LayoutParams subtitleParams = fullWrap();
        subtitleParams.bottomMargin = dp(10);
        root.addView(subtitle, subtitleParams);

        listenSwitch = new Switch(this);
        listenSwitch.setText(Loc.t(this, "Следить в фоне", "Listen in background"));
        listenSwitch.setTextColor(TEXT);
        listenSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(PRIMARY));
        listenSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(
                Color.argb(110, Color.red(PRIMARY), Color.green(PRIMARY), Color.blue(PRIMARY))));
        listenSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.of(this).edit().putBoolean(Prefs.KEY_LISTEN, isChecked).apply();
            if (isChecked) {
                PollerService.start(this);
                toast(Loc.t(this, "Служба запущена: уведомления придут в фон",
                        "Service started: notifications arrive in the background"));
            } else {
                PollerService.stop(this);
                toast(Loc.t(this, "Служба остановлена", "Service stopped"));
            }
        });
        LinearLayout.LayoutParams switchParams = fullWrap();
        switchParams.bottomMargin = dp(8);
        root.addView(listenSwitch, switchParams);

        list = new ListView(this);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(dp(8));
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setClipToPadding(false);
        list.setPadding(0, dp(4), 0, dp(4));
        LinearLayout.LayoutParams listParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(list, listParams);

        emptyView = new TextView(this);
        emptyView.setText(Loc.t(this,
                "Пока пусто.\n\nНажми «Добавить маяк» и введи ключ подключения, который нейросеть выдала в чате.",
                "Nothing here yet.\n\nTap «Add Mayak» and enter the connection key the AI gave you in the chat."));
        emptyView.setTextSize(13);
        emptyView.setTextColor(MUTED);
        emptyView.setPadding(dp(4), dp(16), dp(4), dp(16));
        root.addView(emptyView, fullWrap());

        TextView addBtn = new TextView(this);
        addBtn.setText(Loc.t(this, "Добавить маяк", "Add Mayak"));
        addBtn.setTextColor(Color.WHITE);
        addBtn.setTextSize(16);
        addBtn.setTypeface(null, Typeface.BOLD);
        addBtn.setGravity(android.view.Gravity.CENTER);
        addBtn.setPadding(0, dp(14), 0, dp(14));
        addBtn.setBackground(rounded(PRIMARY, 22));
        addBtn.setOnClickListener(v -> addProject());
        LinearLayout.LayoutParams addParams = fullWrap();
        addParams.topMargin = dp(6);
        root.addView(addBtn, addParams);

        list.setOnItemClickListener((parent, view, position, id) -> open(projects.get(position).id));
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(projects.get(position));
            return true;
        });

        return root;
    }

    private void openSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));

        TextView langTitle = new TextView(this);
        langTitle.setText(Loc.t(this, "Язык интерфейса", "Interface language"));
        langTitle.setTextSize(13);
        langTitle.setTextColor(MUTED);
        box.addView(langTitle, fullWrap());

        final android.widget.RadioGroup langGroup = new android.widget.RadioGroup(this);
        android.widget.RadioButton ru = new android.widget.RadioButton(this);
        ru.setId(1);
        ru.setText("Русский");
        ru.setTextColor(TEXT);
        android.widget.RadioButton en = new android.widget.RadioButton(this);
        en.setId(2);
        en.setText("English");
        en.setTextColor(TEXT);
        langGroup.addView(ru);
        langGroup.addView(en);
        langGroup.check(Loc.isEn(this) ? 2 : 1);
        box.addView(langGroup, fullWrap());

        TextView themeTitle = new TextView(this);
        themeTitle.setText(Loc.t(this, "Тема", "Theme"));
        themeTitle.setTextSize(13);
        themeTitle.setTextColor(MUTED);
        themeTitle.setPadding(0, dp(12), 0, 0);
        box.addView(themeTitle, fullWrap());

        final android.widget.RadioGroup themeGroup = new android.widget.RadioGroup(this);
        String[][] themes = {
                {"11", Loc.t(this, "Светлая", "Light")},
                {"12", Loc.t(this, "Тёмная", "Dark")},
                {"13", Loc.t(this, "Как в системе", "System")}
        };
        for (String[] item : themes) {
            android.widget.RadioButton button = new android.widget.RadioButton(this);
            button.setId(Integer.parseInt(item[0]));
            button.setText(item[1]);
            button.setTextColor(TEXT);
            themeGroup.addView(button);
        }
        String mode = Theme.mode(this);
        themeGroup.check(Theme.LIGHT.equals(mode) ? 11 : Theme.DARK.equals(mode) ? 12 : 13);
        box.addView(themeGroup, fullWrap());

        new AlertDialog.Builder(this)
                .setTitle(Loc.t(this, "Настройки", "Settings"))
                .setView(box)
                .setPositiveButton(Loc.t(this, "Применить", "Apply"), (dialog, which) -> {
                    String lang = langGroup.getCheckedRadioButtonId() == 2 ? Loc.EN : Loc.RU;
                    int themeId = themeGroup.getCheckedRadioButtonId();
                    String theme = themeId == 11 ? Theme.LIGHT : themeId == 12 ? Theme.DARK : Theme.SYSTEM;
                    Prefs.of(this).edit()
                            .putString(Prefs.KEY_LANG, lang)
                            .putString(Theme.KEY, theme)
                            .apply();
                    if (Prefs.of(this).getBoolean(Prefs.KEY_LISTEN, false)) {
                        PollerService.stop(this);
                        PollerService.start(this);
                    }
                    recreate();
                })
                .setNegativeButton(Loc.t(this, "Отмена", "Cancel"), null)
                .show();
    }

    private void open(String id) {
        Intent intent = new Intent(this, ProjectActivity.class);
        intent.putExtra(EXTRA_ID, id);
        startActivity(intent);
    }

    private void addProject() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText nameInput = new EditText(this);
        nameInput.setHint(Loc.t(this, "Название проекта, например «Практика»", "Project name, e.g. \"DeepSeek chat\""));
        box.addView(nameInput, fullWrap());

        final EditText codeInput = new EditText(this);
        codeInput.setHint(Loc.t(this, "Ключ подключения, например 7q2f9c", "Connection key, e.g. 7q2f9c"));
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(codeInput, fullWrap());

        TextView hint = new TextView(this);
        hint.setText(Loc.t(this,
                "Ключ нейросеть выдаёт в чате, когда ты прикрепляешь к нему файл Маяк.md.",
                "The AI gives you the key when you attach the Mayak.md file to the chat."));
        hint.setTextSize(11);
        hint.setTextColor(MUTED);
        box.addView(hint, fullWrap());

        new AlertDialog.Builder(this)
                .setTitle(Loc.t(this, "Новый маяк", "New Mayak"))
                .setView(box)
                .setPositiveButton(Loc.t(this, "Добавить", "Add"), (dialog, which) -> {
                    String code = codeInput.getText().toString().trim();
                    if (code.isEmpty()) {
                        toast(Loc.t(this, "Без ключа маяк не подключить", "A key is required"));
                        return;
                    }
                    Project project = Project.create(nameInput.getText().toString(), code, Prefs.DEFAULT_SERVER);
                    for (Project existing : Projects.load(this)) {
                        if (existing.topic.equals(project.topic)) {
                            toast(Loc.t(this, "Такой маяк уже добавлен", "This Mayak already exists"));
                            return;
                        }
                    }
                    Projects.upsert(this, project);
                    PollerService.start(this);
                    Prefs.of(this).edit().putBoolean(Prefs.KEY_LISTEN, true).apply();
                    binding = true;
                    listenSwitch.setChecked(true);
                    binding = false;
                    reload();
                    checkConnection(project);
                })
                .setNegativeButton(Loc.t(this, "Отмена", "Cancel"), null)
                .show();
    }

    /** Проверка связи с каналом после ввода ключа: успешное или неуспешное подключение. */
    private void checkConnection(Project project) {
        new Thread(() -> {
            boolean ok = false;
            String error = "";
            try {
                String url = NtfyClient.normalizeServer(project.server) + "/" + project.topic
                        + "/json?poll=1&since=all";
                NtfyClient.get(url, 15000);
                ok = true;
            } catch (Exception e) {
                error = e.getMessage() == null ? "" : e.getMessage();
            }
            project.connected = ok;
            Projects.upsert(this, project);
            final boolean success = ok;
            final String reason = error;
            runOnUiThread(() -> {
                reload();
                new AlertDialog.Builder(this)
                        .setTitle(success
                                ? Loc.t(this, "Подключение успешно", "Connected")
                                : Loc.t(this, "Не удалось подключиться", "Connection failed"))
                        .setMessage(success
                                ? Loc.t(this, "Связь с каналом есть. Ждём сообщения от нейросети.",
                                        "The channel is reachable. Waiting for the AI to write.")
                                : Loc.t(this, "Проверь интернет и ключ. ", "Check the internet and the key. ") + reason)
                        .setPositiveButton(Loc.t(this, "ОК", "OK"), (d, w) -> open(project.id))
                        .show();
            });
        }, "mayak-connect").start();
    }

    private void confirmDelete(Project project) {
        new AlertDialog.Builder(this)
                .setTitle(Loc.t(this, "Убрать маяк?", "Remove Mayak?"))
                .setMessage(project.name + "\n" + Loc.t(this, "Ключ: ", "Key: ") + project.topic)
                .setPositiveButton(Loc.t(this, "Убрать", "Remove"), (dialog, which) -> {
                    Projects.remove(this, project.id);
                    MessageStore.clear(this, project.topic);
                    reload();
                })
                .setNegativeButton(Loc.t(this, "Оставить", "Keep"), null)
                .show();
    }

    private void askNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private LinearLayout.LayoutParams fullWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private String subtitle(Project project) {
        StringBuilder builder = new StringBuilder();
        if (project.lastText.isEmpty()) {
            builder.append(Loc.t(this, "сообщений пока не было", "no messages yet"));
        } else {
            builder.append(project.lastText);
            if (builder.length() > 70) {
                builder.setLength(70);
                builder.append('…');
            }
            builder.append("  ·  ").append(DateFormat.format("dd.MM HH:mm", new Date(project.lastTime)));
        }
        if (project.contextPercent >= 0) {
            builder.append("  ·  ").append(Loc.t(this, "контекст ", "context ")).append(project.contextPercent).append('%');
        }
        if (project.connected != null) {
            builder.append("  ·  ").append(project.connected
                    ? Loc.t(this, "подключено", "connected")
                    : Loc.t(this, "нет связи", "no connection"));
        }
        return builder.toString();
    }

    private final class ProjectAdapter extends BaseAdapter {

        @Override
        public int getCount() {
            return projects.size();
        }

        @Override
        public Object getItem(int position) {
            return projects.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            if (convertView instanceof LinearLayout) {
                row = (LinearLayout) convertView;
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(18), dp(14), dp(18), dp(14));
                row.setBackground(rounded(CARD, 16));

                TextView name = new TextView(MainActivity.this);
                name.setId(1);
                name.setTextSize(17);
                name.setTextColor(TEXT);
                name.setTypeface(null, Typeface.BOLD);
                row.addView(name);

                TextView info = new TextView(MainActivity.this);
                info.setId(2);
                info.setTextSize(12);
                info.setTextColor(MUTED);
                row.addView(info);
            }

            Project project = projects.get(position);
            ((TextView) row.findViewById(1)).setText(project.name);
            ((TextView) row.findViewById(2)).setText(subtitle(project));
            return row;
        }
    }
}

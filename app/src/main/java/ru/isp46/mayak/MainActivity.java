package ru.isp46.mayak;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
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

    private final List<Project> projects = new ArrayList<>();
    private final ProjectAdapter adapter = new ProjectAdapter();

    private ListView list;
    private Switch listenSwitch;
    private TextView emptyView;
    private boolean binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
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

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(246, 248, 252));
        root.setPadding(dp(16), dp(16), dp(16), dp(10));

        TextView title = new TextView(this);
        title.setText("Маяк");
        title.setTextSize(26);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title, fullWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Следи за любым проектом из DeepSeek. Ошибки, вопросы и остаток контекста придут на телефон.");
        subtitle.setTextSize(13);
        subtitle.setTextColor(Color.rgb(84, 96, 114));
        LinearLayout.LayoutParams subtitleParams = fullWrap();
        subtitleParams.bottomMargin = dp(12);
        root.addView(subtitle, subtitleParams);

        listenSwitch = new Switch(this);
        listenSwitch.setText("Следить в фоне");
        listenSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (binding) {
                return;
            }
            Prefs.of(this).edit().putBoolean(Prefs.KEY_LISTEN, isChecked).apply();
            if (isChecked) {
                PollerService.start(this);
                toast("Служба запущена: уведомления придут в фон");
            } else {
                PollerService.stop(this);
                toast("Служба остановлена");
            }
        });
        LinearLayout.LayoutParams switchParams = fullWrap();
        switchParams.bottomMargin = dp(8);
        root.addView(listenSwitch, switchParams);

        list = new ListView(this);
        list.setAdapter(adapter);
        list.setDividerHeight(1);
        list.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams listParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(list, listParams);

        emptyView = new TextView(this);
        emptyView.setText("Пока пусто.\n\nНажми «Добавить маяк» и введи код, который агент выдал на компьютере.");
        emptyView.setTextSize(13);
        emptyView.setTextColor(Color.rgb(110, 120, 136));
        emptyView.setPadding(dp(8), dp(16), dp(8), dp(16));
        root.addView(emptyView, fullWrap());

        Button addBtn = new Button(this);
        addBtn.setText("Добавить маяк");
        addBtn.setAllCaps(false);
        LinearLayout.LayoutParams addParams = fullWrap();
        addParams.topMargin = dp(8);
        root.addView(addBtn, addParams);

        list.setOnItemClickListener((parent, view, position, id) -> open(projects.get(position).id));
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(projects.get(position));
            return true;
        });
        addBtn.setOnClickListener(v -> addProject());

        return root;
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
        nameInput.setHint("Название проекта, например «Практика ИСП-46»");
        box.addView(nameInput, fullWrap());

        final EditText codeInput = new EditText(this);
        codeInput.setHint("Код маяка, например 7q2f9c");
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(codeInput, fullWrap());

        TextView hint = new TextView(this);
        hint.setText("Код выдаёт агент на компьютере. Из кода получается канал маяка: его видят только те, кто знает код.");
        hint.setTextSize(11);
        hint.setTextColor(Color.rgb(110, 120, 136));
        box.addView(hint, fullWrap());

        new AlertDialog.Builder(this)
                .setTitle("Новый маяк")
                .setView(box)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    String code = codeInput.getText().toString().trim();
                    if (code.isEmpty()) {
                        toast("Без кода маяк не подключить");
                        return;
                    }
                    Project project = Project.create(nameInput.getText().toString(), code, Prefs.DEFAULT_SERVER);
                    for (Project existing : Projects.load(this)) {
                        if (existing.topic.equals(project.topic)) {
                            toast("Такой маяк уже добавлен");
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
                    open(project.id);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void confirmDelete(Project project) {
        new AlertDialog.Builder(this)
                .setTitle("Убрать маяк?")
                .setMessage(project.name + "\nКанал: " + project.topic)
                .setPositiveButton("Убрать", (dialog, which) -> {
                    Projects.remove(this, project.id);
                    MessageStore.clear(project.topic);
                    reload();
                })
                .setNegativeButton("Оставить", null)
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
            builder.append("сообщений пока не было");
        } else {
            builder.append(project.lastText);
            if (builder.length() > 70) {
                builder.setLength(70);
                builder.append('…');
            }
            builder.append("  ·  ").append(DateFormat.format("dd.MM HH:mm", new Date(project.lastTime)));
        }
        if (project.contextPercent >= 0) {
            builder.append("  ·  контекст ").append(project.contextPercent).append('%');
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
                row.setPadding(dp(16), dp(12), dp(16), dp(12));

                TextView name = new TextView(MainActivity.this);
                name.setId(1);
                name.setTextSize(16);
                name.setTypeface(null, Typeface.BOLD);
                row.addView(name);

                TextView info = new TextView(MainActivity.this);
                info.setId(2);
                info.setTextSize(12);
                info.setTextColor(Color.rgb(96, 108, 124));
                row.addView(info);
            }

            Project project = projects.get(position);
            ((TextView) row.findViewById(1)).setText(project.name);
            ((TextView) row.findViewById(2)).setText(subtitle(project));
            return row;
        }
    }
}

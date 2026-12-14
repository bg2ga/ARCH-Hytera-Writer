package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Edit PDC760/PDC680 programmable-key functions and key-sync locks in the RCDB workspace. */
public class ProgramKeysActivity extends SwipeBackActivity {
    private RcdbWorkspace workspace;
    private final List<Spinner> functionViews = new ArrayList<>();
    private final List<Integer> originalValues = new ArrayList<>();
    private final List<CheckBox> lockViews = new ArrayList<>();
    private EditText longPressInput;
    private EditText sk1LongPressInput;
    private TextView status;
    private Button saveButton;
    private boolean loaded;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        workspace = RcdbWorkspace.get(this);
        buildUi();
        loadConfiguration();
    }

    private void buildUi() {
        LinearLayout root = UiKit.root(this);
        LinearLayout header = UiKit.row(this);
        Button back = UiKit.outlineButton(this, "← 返回", UiKit.PRIMARY);
        back.setTextSize(12);
        back.setMinHeight(0);
        back.setMinimumHeight(0);
        back.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 5), UiKit.dp(this, 8), UiKit.dp(this, 5));
        back.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        header.addView(back, new LinearLayout.LayoutParams(UiKit.dp(this, 64), UiKit.dp(this, 34)));
        TextView title = UiKit.title(this, "可编程按键");
        title.setTextSize(20);
        title.setPadding(UiKit.dp(this, 8), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(header);
        TextView subtitle = UiKit.text(this, "PDC760 / PDC680 兼容 · 修改先保存到工作区，回主界面统一“写入重启”", 11, UiKit.MUTED);
        subtitle.setPadding(0, UiKit.dp(this, 2), 0, UiKit.dp(this, 4));
        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, UiKit.dp(this, 8));

        TextView info = UiKit.text(this, "功能名称按海能达 MDM DMR Programming Key 列表整理。未配备对应实体键的机型，将该项保持为“无”即可。", 11, UiKit.PRIMARY_DARK);
        info.setLineSpacing(UiKit.dp(this, 2), 1.0f);
        info.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8));
        info.setBackground(UiKit.rounded(Color.rgb(232, 247, 250), 9, this));
        content.addView(info, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int bindingIndex = 0;
        for (int group = 0; group < ProgramKeyConfig.GROUP_TITLES.length; group++) {
            LinearLayout sectionTitle = UiKit.row(this);
            TextView name = UiKit.sectionLabel(this, ProgramKeyConfig.GROUP_TITLES[group]);
            name.setTextSize(13.5f);
            sectionTitle.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView hint = UiKit.text(this, ProgramKeyConfig.GROUP_HINTS[group], 10, UiKit.MUTED);
            hint.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 11), 0, UiKit.dp(this, 4));
            sectionTitle.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            content.addView(sectionTitle);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 4), UiKit.dp(this, 10), UiKit.dp(this, 4));
            card.setBackground(UiKit.bordered(Color.WHITE, UiKit.LINE, this));
            for (int i = 0; i < ProgramKeyConfig.GROUP_COUNT[group]; i++, bindingIndex++) {
                LinearLayout row = UiKit.row(this);
                row.setPadding(0, UiKit.dp(this, 2), 0, UiKit.dp(this, 2));
                TextView label = UiKit.text(this, ProgramKeyConfig.BINDING_LABELS[bindingIndex], 13, UiKit.TEXT);
                label.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(label, new LinearLayout.LayoutParams(UiKit.dp(this, 54), UiKit.dp(this, 38)));
                Spinner spinner = new Spinner(this);
                spinner.setMinimumHeight(UiKit.dp(this, 38));
                spinner.setPadding(0, 0, 0, 0);
                row.addView(spinner, new LinearLayout.LayoutParams(0, UiKit.dp(this, 38), 1));
                card.addView(row);
                functionViews.add(spinner);
                originalValues.add(-1);
            }
            content.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        content.addView(UiKit.sectionLabel(this, "长按判定时间（毫秒）"));
        LinearLayout durationCard = new LinearLayout(this);
        durationCard.setOrientation(LinearLayout.VERTICAL);
        durationCard.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 5), UiKit.dp(this, 10), UiKit.dp(this, 5));
        durationCard.setBackground(UiKit.bordered(Color.WHITE, UiKit.LINE, this));
        longPressInput = durationRow(durationCard, "可编程键长按时间", ProgramKeyConfig.DEFAULT_LONG_PRESS, "2000");
        sk1LongPressInput = durationRow(durationCard, "SK1 / 智能键长按时间", ProgramKeyConfig.DEFAULT_SK1_LONG_PRESS, "500");
        content.addView(durationCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lockTitle = UiKit.sectionLabel(this, "同步锁定");
        content.addView(lockTitle);
        TextView lockHint = UiKit.text(this, "启用后，锁键操作会同时锁定对应按键或旋钮。", 10.5f, UiKit.MUTED);
        lockHint.setPadding(UiKit.dp(this, 2), 0, 0, UiKit.dp(this, 4));
        content.addView(lockHint);
        LinearLayout lockCard = new LinearLayout(this);
        lockCard.setOrientation(LinearLayout.VERTICAL);
        lockCard.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 3), UiKit.dp(this, 6), UiKit.dp(this, 3));
        lockCard.setBackground(UiKit.bordered(Color.WHITE, UiKit.LINE, this));
        for (String label : ProgramKeyConfig.LOCK_LABELS) {
            CheckBox box = new CheckBox(this);
            box.setText(label);
            box.setTextSize(13);
            box.setTextColor(UiKit.TEXT);
            box.setPadding(UiKit.dp(this, 2), UiKit.dp(this, 4), UiKit.dp(this, 2), UiKit.dp(this, 4));
            lockCard.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            lockViews.add(box);
        }
        content.addView(lockCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = UiKit.status(this);
        root.addView(status, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout actions = UiKit.row(this);
        Button reset = UiKit.outlineButton(this, "恢复模板默认值", UiKit.WARN);
        reset.setTextSize(13);
        reset.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { confirmReset(); } });
        actions.addView(reset, new LinearLayout.LayoutParams(0, UiKit.dp(this, 44), 1));
        saveButton = UiKit.button(this, "保存配置", UiKit.ACCENT);
        saveButton.setEnabled(false);
        saveButton.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { saveConfiguration(); } });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, UiKit.dp(this, 44), 1);
        slp.setMargins(UiKit.dp(this, 7), 0, 0, 0);
        actions.addView(saveButton, slp);
        root.addView(actions);
        setContentView(root);
    }

    private EditText durationRow(LinearLayout parent, String labelText, int fallback, String hint) {
        LinearLayout row = UiKit.row(this);
        row.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 3));
        TextView label = UiKit.text(this, labelText, 13, UiKit.TEXT);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(label, new LinearLayout.LayoutParams(0, UiKit.dp(this, 38), 1.5f));
        EditText input = UiKit.input(this, hint, String.valueOf(fallback), false);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(14);
        row.addView(input, new LinearLayout.LayoutParams(UiKit.dp(this, 82), UiKit.dp(this, 38)));
        TextView unit = UiKit.text(this, "ms", 12, UiKit.MUTED);
        unit.setGravity(Gravity.CENTER);
        row.addView(unit, new LinearLayout.LayoutParams(UiKit.dp(this, 28), UiKit.dp(this, 38)));
        parent.addView(row);
        return input;
    }

    private void loadConfiguration() {
        try {
            ProgramKeyConfig.Snapshot snapshot = workspace.readProgramKeys();
            bindSnapshot(snapshot.functions, snapshot.longPressDuration, snapshot.sk1LongPressDuration, snapshot.locks);
            loaded = true;
            saveButton.setEnabled(true);
            status.setText("已从工作区读取。当前按键与 MDM DMR Programming Key 表一致。");
        } catch (final Throwable error) {
            loaded = false;
            saveButton.setEnabled(false);
            status.setText("读取可编程按键失败：" + MainActivity.shortError(error));
        }
    }

    private void bindSnapshot(int[] functions, int longPressDuration, int sk1LongPressDuration, boolean[] locks) {
        for (int i = 0; i < functionViews.size(); i++) {
            int value = i < functions.length ? functions[i] : 0;
            originalValues.set(i, value);
            String[] options = ProgramKeyConfig.optionsFor(value);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            Spinner spinner = functionViews.get(i);
            spinner.setAdapter(adapter);
            spinner.setSelection(value >= 0 && value < ProgramKeyConfig.FUNCTIONS.length ? value : ProgramKeyConfig.FUNCTIONS.length);
        }
        longPressInput.setText(String.valueOf(longPressDuration));
        sk1LongPressInput.setText(String.valueOf(sk1LongPressDuration));
        for (int i = 0; i < lockViews.size(); i++) lockViews.get(i).setChecked(i < locks.length && locks[i]);
    }

    private void confirmReset() {
        if (!loaded) return;
        new AlertDialog.Builder(this).setTitle("恢复模板默认值")
            .setMessage("将恢复海能达 DMR 模板中的默认可编程按键、长按时间和同步锁定设置。\n\n只修改当前工作区，点击“保存配置”后才生效。")
            .setPositiveButton("恢复默认", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { restoreDefaults(); } })
            .setNegativeButton("取消", null).show();
    }

    private void restoreDefaults() {
        bindSnapshot(ProgramKeyConfig.DEFAULT_FUNCTIONS, ProgramKeyConfig.DEFAULT_LONG_PRESS, ProgramKeyConfig.DEFAULT_SK1_LONG_PRESS, ProgramKeyConfig.DEFAULT_LOCKS);
        status.setText("已填入模板默认值；点击“保存配置”后写入工作区。");
    }

    private void saveConfiguration() {
        if (!loaded) return;
        try {
            int[] functions = new int[functionViews.size()];
            for (int i = 0; i < functionViews.size(); i++) {
                functions[i] = ProgramKeyConfig.selectedFunction(originalValues.get(i), functionViews.get(i).getSelectedItemPosition());
            }
            int longPress = parseDuration(longPressInput, "可编程键长按时间");
            int sk1LongPress = parseDuration(sk1LongPressInput, "SK1 / 智能键长按时间");
            boolean[] locks = new boolean[lockViews.size()];
            for (int i = 0; i < locks.length; i++) locks[i] = lockViews.get(i).isChecked();
            workspace.saveProgramKeys(functions, longPress, sk1LongPress, locks);
            for (int i = 0; i < functions.length; i++) originalValues.set(i, functions[i]);
            status.setText("已保存到工作区，返回主界面后统一“写入重启”。");
            new AlertDialog.Builder(this).setTitle("可编程按键已保存")
                .setMessage("配置已保存到 RCDB 工作区。\n\n请返回主界面，点击“写入重启”后设备才会生效。")
                .setPositiveButton("返回主界面", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { finish(); } })
                .setNegativeButton("继续编辑", null).show();
        } catch (final Throwable error) {
            status.setText("保存失败：" + MainActivity.shortError(error));
        }
    }

    private static int parseDuration(EditText input, String label) throws Exception {
        int value;
        try { value = Integer.parseInt(input.getText().toString().trim()); }
        catch (Throwable t) { throw new Exception(label + "格式错误"); }
        if (value < 100 || value > 10000) throw new Exception(label + "应在 100–10000 毫秒之间");
        return value;
    }
}

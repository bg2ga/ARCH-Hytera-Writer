package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Secondary menu for settings that do not belong on the main channel screen. */
public class MoreActivity extends SwipeBackActivity {
    static final String EXTRA_OPEN_BACKUP = "open_backup";

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = UiKit.root(this);
        LinearLayout header = UiKit.row(this);
        Button back = UiKit.outlineButton(this, "← 返回", UiKit.PRIMARY);
        back.setTextSize(12);
        back.setMinHeight(0);
        back.setMinimumHeight(0);
        back.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 5), UiKit.dp(this, 8), UiKit.dp(this, 5));
        back.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); } });
        header.addView(back, new LinearLayout.LayoutParams(UiKit.dp(this, 64), UiKit.dp(this, 34)));
        TextView title = UiKit.title(this, "更多功能");
        title.setTextSize(20);
        title.setPadding(UiKit.dp(this, 8), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(header);
        TextView sub = UiKit.text(this, "这里放置不常用的设备设置与维护功能；所有修改仍在主界面统一写入重启。", 11.5f, UiKit.MUTED);
        sub.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 8));
        root.addView(sub);

        root.addView(UiKit.sectionLabel(this, "按键设置"));
        root.addView(featureCard("可编程按键", "设置 SK2 / SK3 / P1 / P2 / P3 / TK 的短按、长按、双击功能及同步锁定", new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MoreActivity.this, ProgramKeysActivity.class)); }
        }));

        root.addView(UiKit.sectionLabel(this, "数据与维护"));
        root.addView(featureCard("RCDB 备份与恢复", "查看首次读取自动保留的原始备份、历史读写备份，并选择一份恢复", new View.OnClickListener() {
            public void onClick(View v) {
                setResult(RESULT_OK, new Intent().putExtra(EXTRA_OPEN_BACKUP, true));
                finish();
            }
        }));
        root.addView(featureCard("兼容说明", "查看 PDC760 / PDC680 自定义按键字段、机型差异和写入注意事项", new View.OnClickListener() {
            public void onClick(View v) { showCompatibility(); }
        }));

        TextView footer = UiKit.text(this, "ARCH-海能达助手", 11, UiKit.MUTED);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, UiKit.dp(this, 12), 0, 0);
        root.addView(footer);
        setContentView(root);
    }

    private View featureCard(String title, String description, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 11), UiKit.dp(this, 14), UiKit.dp(this, 11));
        card.setBackground(UiKit.bordered(UiKit.CARD, UiKit.LINE, this));
        card.setClickable(true);
        card.setOnClickListener(click);
        TextView heading = UiKit.text(this, title + "   ›", 16, UiKit.PRIMARY_DARK);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(heading, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView body = UiKit.text(this, description, 11.5f, UiKit.MUTED);
        body.setPadding(0, UiKit.dp(this, 3), 0, 0);
        body.setLineSpacing(UiKit.dp(this, 2), 1.0f);
        card.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 2), 0, UiKit.dp(this, 7));
        card.setLayoutParams(lp);
        return card;
    }

    private void showCompatibility() {
        new AlertDialog.Builder(this).setTitle("PDC760 / PDC680 兼容说明")
            .setMessage("可编程按键数据来自海能达 MDM DMR Programming Key 定义：\n\n"
                + "• Comm_Hardware 配置块 50：SK2、SK3、P1、P2、P3、TK 功能及长按时间\n"
                + "• Comm_UI 配置块 591：按键同步锁定\n"
                + "• PDC760 与 PDC680 的 DMR RCDB 在这两个块中使用相同偏移，可直接共用本页编辑\n\n"
                + "不同型号实际配备的实体键不同；设备未提供的按键保持“无”即可。保存后必须返回主界面执行“写入重启”。")
            .setPositiveButton("知道了", null).show();
    }
}

package com.ham.pdcwriter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class ContactsActivity extends SwipeBackActivity {
    private final List<String[]> data = new ArrayList<>();
    private Dsp dsp;
    private ListView list;
    private ContactAdapter adapter;
    private TextView status;
    private boolean loading;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
        refresh();
    }

    private void buildUi() {
        LinearLayout root = UiKit.root(this);
        TextView title = UiKit.title(this, "通讯录");
        root.addView(title);
        TextView hint = UiKit.text(this, "点按编辑，长按删除；左右滑动返回上一级。支持个呼/组呼类型。", 12, UiKit.MUTED);
        hint.setPadding(0, 0, 0, UiKit.dp(this, 5));
        root.addView(hint);
        LinearLayout tableHeader = UiKit.row(this);
        tableHeader.setBackground(UiKit.rounded(UiKit.TABLE_HEADER, 8, this));
        tableHeader.addView(contactHeaderCell("名称"), new LinearLayout.LayoutParams(0, UiKit.dp(this, 34), 1.45f));
        tableHeader.addView(contactHeaderCell("DMR ID"), new LinearLayout.LayoutParams(0, UiKit.dp(this, 34), 1.0f));
        tableHeader.addView(contactHeaderCell("类型"), new LinearLayout.LayoutParams(0, UiKit.dp(this, 34), 0.65f));
        root.addView(tableHeader);
        list = new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(UiKit.LINE));
        list.setDividerHeight(1);
        list.setBackground(UiKit.rounded(Color.WHITE, 8, this));
        list.setPadding(UiKit.dp(this, 4), 0, UiKit.dp(this, 4), 0);
        list.setClipToPadding(false);
        adapter = new ContactAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                editDialog(data.get(position));
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                deleteDialog(data.get(position));
                return true;
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = UiKit.status(this);
        root.addView(status);
        LinearLayout actions = UiKit.row(this);
        Button refresh = UiKit.outlineButton(this, "刷新", UiKit.PRIMARY);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refresh(); }
        });
        actions.addView(refresh, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button add = UiKit.button(this, "＋ 新增联系人", UiKit.ACCENT);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editDialog(null); }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2);
        addLp.setMargins(UiKit.dp(this, 8), 0, 0, 0);
        actions.addView(add, addLp);
        root.addView(actions);
        setContentView(root);
    }

    private TextView contactHeaderCell(String text) {
        TextView v = UiKit.text(this, text, 10, Color.WHITE);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(UiKit.dp(this, 6), 0, UiKit.dp(this, 3), 0);
        return v;
    }
    private void refresh() {
        if (loading) return;
        loading = true;
        status.setText("正在读取通讯录…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    final List<String[]> loaded = new ArrayList<>(dsp.contacts());
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            data.clear(); data.addAll(loaded); adapter.notifyDataSetChanged();
                            status.setText("共 " + data.size() + " 条联系人");
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            status.setText("通讯录读取失败: " + MainActivity.shortError(t));
                        }
                    });
                }
            }
        }, "pdc760-contacts").start();
    }

    private void editDialog(final String[] original) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(UiKit.dp(this, 22), UiKit.dp(this, 6), UiKit.dp(this, 22), 0);
        Spinner type = new Spinner(this);
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"个呼", "组呼"});
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(typeAdapter);
        form.addView(UiKit.labeledField(this, "联系人类型", type));
        EditText id = UiKit.input(this, "DMR ID，1-16777215", "", true);
        form.addView(UiKit.labeledField(this, "DMR ID", id));
        EditText alias = UiKit.input(this, "联系人名称", "", false);
        form.addView(UiKit.labeledField(this, "联系人名称", alias));
        if (original != null) {
            id.setText(original[0]);
            alias.setText(original[1]);
            type.setSelection("1".equals(original[2]) ? 1 : 0);
        }
        new AlertDialog.Builder(this)
                .setTitle(original == null ? "新增联系人" : "编辑联系人")
                .setView(form)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        int t = type.getSelectedItemPosition();
                        int cid = parseInt(id.getText().toString(), -1);
                        String name = alias.getText().toString().trim();
                        if (cid <= 0 || cid > 16777215 || name.length() == 0) {
                            status.setText("DMR ID 或联系人名称无效");
                            return;
                        }
                        writeContact(original, t, cid, name);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void writeContact(final String[] original, final int type, final int id, final String name) {
        status.setText("正在写入通讯录…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    int ret;
                    if (original == null) {
                        ret = dsp.contactAdd(type, id, name);
                    } else {
                        int oldType = parseInt(original[2], 0);
                        int oldId = parseInt(original[0], 0);
                        if (oldType == type && oldId == id) {
                            ret = dsp.contactEdit(type, id, name);
                        } else {
                            ret = dsp.contactAdd(type, id, name);
                            Thread.sleep(1400);
                            boolean found = false;
                            for (String[] c : dsp.contacts()) {
                                if (parseInt(c[0], -1) == id && parseInt(c[2], -1) == type && name.equals(c[1])) found = true;
                            }
                            if (!found) throw new Exception("新增联系人回读验证失败，原联系人未删除");
                            dsp.contactDel(oldType, oldId);
                        }
                    }
                    Thread.sleep(1200);
                    final int result = ret;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            status.setText("通讯录写入返回 " + result + "，正在刷新…");
                            refresh();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("通讯录写入失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-contact-write").start();
    }

    private void deleteDialog(final String[] c) {
        new AlertDialog.Builder(this)
                .setTitle("删除联系人")
                .setMessage(c[0] + "  " + c[1])
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) { delete(c); }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void delete(final String[] c) {
        status.setText("正在删除联系人…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    final int ret = dsp.contactDel(parseInt(c[2], 0), parseInt(c[0], 0));
                    Thread.sleep(1000);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            status.setText("删除返回 " + ret + "，正在刷新…");
                            refresh();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("删除失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-contact-delete").start();
    }

    private final class ContactAdapter extends BaseAdapter {
        @Override public int getCount() { return data.size(); }
        @Override public Object getItem(int position) { return data.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            String[] c = data.get(position);
            int type = parseInt(c[2], 0);
            LinearLayout row = new LinearLayout(ContactsActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiKit.dp(ContactsActivity.this, 54));
            row.setBackgroundColor(position % 2 == 0 ? Color.WHITE : UiKit.ROW_ALT);
            TextView name = bodyCell(c[1], 1.45f, UiKit.PRIMARY, true);
            TextView id = bodyCell(c[0], 1.0f, UiKit.TEXT, false);
            TextView kind = bodyCell(type == 1 ? "组呼" : "个呼", 0.65f, type == 1 ? UiKit.ACCENT : UiKit.WARN, true);
            row.addView(name, new LinearLayout.LayoutParams(0, UiKit.dp(ContactsActivity.this, 54), 1.45f));
            row.addView(id, new LinearLayout.LayoutParams(0, UiKit.dp(ContactsActivity.this, 54), 1.0f));
            row.addView(kind, new LinearLayout.LayoutParams(0, UiKit.dp(ContactsActivity.this, 54), 0.65f));
            return row;
        }

        private TextView bodyCell(String text, float weight, int color, boolean bold) {
            TextView v = UiKit.text(ContactsActivity.this, text, 11.5f, color);
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setPadding(UiKit.dp(ContactsActivity.this, 6), 0, UiKit.dp(ContactsActivity.this, 3), 0);
            if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
            return v;
        }
    }
    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }
}

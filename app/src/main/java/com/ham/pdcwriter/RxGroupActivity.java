package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class RxGroupActivity extends SwipeBackActivity {
    private final List<Object> groups = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private Dsp dsp;
    private ListView list;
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
        TextView title = UiKit.title(this, "接收组管理");
        root.addView(title);
        TextView hint = UiKit.text(this, "点按查看成员；左右滑动返回上一级", 11, UiKit.MUTED);
        hint.setPadding(0, 0, 0, UiKit.dp(this, 4));
        root.addView(hint);

        LinearLayout header = UiKit.row(this);
        header.setBackground(UiKit.rounded(UiKit.TABLE_HEADER, 8, this));
        header.addView(headerCell("接收组名称"), new LinearLayout.LayoutParams(0, UiKit.dp(this, 34), 1.4f));
        header.addView(headerCell("组 ID"), new LinearLayout.LayoutParams(0, UiKit.dp(this, 34), 0.7f));
        root.addView(header);

        list = new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(UiKit.LINE));
        list.setDividerHeight(1);
        list.setBackground(UiKit.rounded(Color.WHITE, 8, this));
        list.setPadding(UiKit.dp(this, 4), 0, UiKit.dp(this, 4), 0);
        list.setClipToPadding(false);
        list.setAdapter(new GroupAdapter());
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                showGroup(position);
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        status = UiKit.status(this);
        root.addView(status);
        Button refresh = UiKit.button(this, "刷新接收组", UiKit.ACCENT);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refresh(); }
        });
        root.addView(refresh, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    private void refresh() {
        if (loading) return;
        loading = true;
        status.setText("正在读取接收组…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    final List<Object> loaded = new ArrayList<>(dsp.rxGroups());
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            groups.clear(); groups.addAll(loaded);
                            labels.clear();
                            for (int i = 0; i < groups.size(); i++) {
                                Object g = groups.get(i);
                                labels.add(Dsp.gs(g, "rxGroupName") + "\n索引 " + i);
                            }
                            list.invalidateViews();
                            status.setText("共 " + groups.size() + " 个接收组");
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            status.setText("接收组读取失败: " + MainActivity.shortError(t));
                        }
                    });
                }
            }
        }, "pdc760-rx-groups").start();
    }

    private void showGroup(final int groupPosition) {
        final Object group = groups.get(groupPosition);
        final String name = Dsp.gs(group, "rxGroupName");
        status.setText("正在读取 " + name + " 成员…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final List<Object> members = new ArrayList<>(dsp.rxGroupItems(groupPosition));
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            String message = members.isEmpty() ? "当前没有成员" : memberText(members);
                            new AlertDialog.Builder(RxGroupActivity.this)
                                    .setTitle(name + " · ID " + Dsp.gi(group, "rxGroupId"))
                                    .setMessage(message)
                                    .setNeutralButton("新增成员", new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) { addMember(groupPosition, members); }
                                    })
                                    .setNegativeButton("删除成员", new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int w) { deleteMember(groupPosition, members); }
                                    })
                                    .setPositiveButton("关闭", null)
                                    .show();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("成员读取失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-rx-members").start();
    }

    private String memberText(List<Object> members) {
        StringBuilder b = new StringBuilder();
        for (Object m : members) {
            b.append(Dsp.gs(m, "callAlias")).append("  ·  ID ").append(Dsp.gi(m, "callId"))
                    .append("  ·  ").append(Dsp.gi(m, "callType") == 1 ? "组呼" : "个呼").append("\n");
        }
        return b.toString();
    }

    private void addMember(final int groupPosition, final List<Object> members) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final List<String[]> contacts = dsp == null ? Dsp.connect().contacts() : dsp.contacts();
                    final List<String> names = new ArrayList<>();
                    final List<Integer> ids = new ArrayList<>();
                    for (String[] c : contacts) {
                        int id = parseInt(c[0], 0);
                        boolean exists = false;
                        for (Object m : members) if (Dsp.gi(m, "callId") == id) exists = true;
                        if (!exists) {
                            ids.add(id);
                            names.add(c[1] + "  ·  " + id + (parseInt(c[2], 0) == 1 ? "  [组呼]" : "  [个呼]"));
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (ids.isEmpty()) {
                                status.setText("没有可新增的联系人");
                                return;
                            }
                            new AlertDialog.Builder(RxGroupActivity.this)
                                    .setTitle("选择要加入接收组的联系人")
                                    .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                                        @Override public void onClick(DialogInterface d, int which) {
                                            writeMember(groupPosition, ids.get(which), true);
                                        }
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("联系人读取失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-rx-add-load").start();
    }

    private void deleteMember(final int groupPosition, final List<Object> members) {
        if (members.isEmpty()) {
            status.setText("当前接收组没有成员");
            return;
        }
        final List<String> names = new ArrayList<>();
        for (Object m : members) {
            names.add(Dsp.gs(m, "callAlias") + "  ·  ID " + Dsp.gi(m, "callId"));
        }
        new AlertDialog.Builder(this)
                .setTitle("选择要删除的成员")
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        writeMember(groupPosition, Dsp.gi(members.get(which), "callId"), false);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void writeMember(final int groupPosition, final int callId, final boolean add) {
        status.setText(add ? "正在新增接收组成员…" : "正在删除接收组成员…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    final int ret = add ? dsp.addRxGroupCall(groupPosition, callId) : dsp.deleteRxGroupCall(groupPosition, callId);
                    Thread.sleep(1200);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            status.setText("接收组返回 " + ret + "，请重新打开查看成员");
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("接收组写入失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-rx-write").start();
    }

    private TextView headerCell(String text) {
        TextView v = UiKit.text(this, text, 10, Color.WHITE);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(UiKit.dp(this, 6), 0, UiKit.dp(this, 3), 0);
        return v;
    }

    private final class GroupAdapter extends BaseAdapter {
        @Override public int getCount() { return groups.size(); }
        @Override public Object getItem(int position) { return groups.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row = new LinearLayout(RxGroupActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiKit.dp(RxGroupActivity.this, 58));
            row.setBackgroundColor(position % 2 == 0 ? Color.WHITE : UiKit.ROW_ALT);
            Object g = groups.get(position);
            TextView name = UiKit.text(RxGroupActivity.this, Dsp.gs(g, "rxGroupName"), 12, UiKit.PRIMARY);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setPadding(UiKit.dp(RxGroupActivity.this, 6), 0, 0, 0);
            TextView id = UiKit.text(RxGroupActivity.this, String.valueOf(Dsp.gi(g, "rxGroupId")), 11, UiKit.MUTED);
            row.addView(name, new LinearLayout.LayoutParams(0, UiKit.dp(RxGroupActivity.this, 58), 1.4f));
            row.addView(id, new LinearLayout.LayoutParams(0, UiKit.dp(RxGroupActivity.this, 58), 0.7f));
            return row;
        }
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }
}

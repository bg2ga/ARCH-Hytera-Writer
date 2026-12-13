package com.ham.pdcwriter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TableLayout;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ChannelEditActivity extends SwipeBackActivity {
    private static final String PREFS = "pdc760_writer";
    private int zoneId;
    private int position;
    private int chIndex;
    private int chType;
    private String originalAlias;
    private long origTx;
    private long origRx;
    private int origPower;
    private int origCc;
    private int origSlot;
    private int origContact;
    private int origGroup;
    private int origCallType;
    private int origSquelch;
    private Dsp dsp;
    private EditText aliasInput;
    private EditText txInput;
    private EditText rxInput;
    private Spinner contactSpinner;
    private Spinner rxGroupSpinner;
    private final java.util.List<Integer> contactIds = new java.util.ArrayList<>();
    private final java.util.List<Integer> rxGroupIds = new java.util.ArrayList<>();

    private EditText squelchInput;
    private Spinner powerSpinner;
    private Spinner ccSpinner;
    private Spinner slotSpinner;
    private Spinner callTypeSpinner;
    private TextView details;
    private TextView status;
    private Button saveButton;
    private boolean restoreMode;
    private final List<TextView> analogValues = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        zoneId = getIntent().getIntExtra("zoneId", 0);
        position = getIntent().getIntExtra("pos", 0);
        chIndex = getIntent().getIntExtra("chIndex", -1);
        chType = getIntent().getIntExtra("chType", 0);
        originalAlias = safe(getIntent().getStringExtra("alias"));
        buildUi();
        loadValues();
    }

    private void buildUi() {
        LinearLayout root = UiKit.root(this);
        root.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 7));

        LinearLayout heading = UiKit.row(this);
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = UiKit.text(this, chType == 1 ? "模拟信道配置" : "数字信道配置", 21, UiKit.PRIMARY_DARK);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titleBox.addView(title);
        details = UiKit.text(this, "正在读取信道参数…", 11, UiKit.MUTED);
        titleBox.addView(details);
        heading.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView badge = UiKit.text(this, chType == 1 ? "ANALOG" : "DIGITAL", 10,
                chType == 1 ? UiKit.WARN : UiKit.ACCENT);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        heading.addView(badge);
        root.addView(heading);

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 8));
        scroll.addView(form);

        txInput = UiKit.input(this, "例如 438.500000", "", true);
        txInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        rxInput = UiKit.input(this, "例如 438.500000", "", true);
        rxInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        TableLayout frequencyTable = UiKit.table(this);
        frequencyTable.addView(UiKit.tableHeader(this, "项目", "频率 / MHz"));
        UiKit.addTableRow(this, frequencyTable, "TX 发射", txInput, false);
        UiKit.addTableRow(this, frequencyTable, "RX 接收", rxInput, true);
        form.addView(UiKit.sectionLabel(this, "频率表"));
        form.addView(frequencyTable, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        aliasInput = UiKit.input(this, "信道名称", originalAlias, false);
        aliasInput.setEnabled(chType != 1);
        powerSpinner = new Spinner(this);
        ArrayAdapter<String> powerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"低功率", "中功率", "高功率"});
        powerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        powerSpinner.setAdapter(powerAdapter);

        TableLayout parameterTable = UiKit.table(this);
        parameterTable.addView(UiKit.tableHeader(this, "参数", "设置"));
        UiKit.addTableRow(this, parameterTable, "信道名称" + (chType == 1 ? "（只读）" : ""), aliasInput, false);
        UiKit.addTableRow(this, parameterTable, "发射功率", powerSpinner, true);

        if (chType == 1) {
            squelchInput = UiKit.input(this, "静噪等级整数", "", true);
            UiKit.addTableRow(this, parameterTable, "静噪等级", squelchInput, false);
        } else {
            ccSpinner = new Spinner(this);
            List<String> ccNames = new ArrayList<>();
            for (int i = 0; i <= 15; i++) ccNames.add("色码 " + i);
            ArrayAdapter<String> ccAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, ccNames);
            ccAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            ccSpinner.setAdapter(ccAdapter);
            UiKit.addTableRow(this, parameterTable, "色码", ccSpinner, false);

            slotSpinner = new Spinner(this);
            ArrayAdapter<String> slotAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                    new String[]{"时隙 1", "时隙 2", "伪集群"});
            slotAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            slotSpinner.setAdapter(slotAdapter);
            UiKit.addTableRow(this, parameterTable, "时隙", slotSpinner, true);

            callTypeSpinner = new Spinner(this);
            ArrayAdapter<String> callAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                    new String[]{"个呼", "组呼", "全呼"});
            callAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            callTypeSpinner.setAdapter(callAdapter);
            UiKit.addTableRow(this, parameterTable, "呼叫类型", callTypeSpinner, false);

            contactSpinner = new Spinner(this);
            UiKit.addTableRow(this, parameterTable, "发射联系人", contactSpinner, true);
            rxGroupSpinner = new Spinner(this);
            UiKit.addTableRow(this, parameterTable, "接收组列表", rxGroupSpinner, false);
        }
        form.addView(UiKit.sectionLabel(this, "信道参数表"));
        form.addView(parameterTable, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (chType == 1) {
            TableLayout analogTable = UiKit.table(this);
            analogTable.addView(UiKit.tableHeader(this, "模拟高级参数", "当前值"));
            String[] labels = new String[]{"RX 亚音", "TX 亚音", "信道间隔", "接收静噪模式", "载波静噪", "发射允许",
                    "TX 超时", "TOT 预警", "TOT 重锁", "TOT 重置", "VOX", "Talkaround", "压缩/扩展", "扰频",
                    "RSSI 阈值", "CTCSS 尾音"};
            for (int i = 0; i < labels.length; i++) {
                TextView value = UiKit.text(this, "—", 11, UiKit.MUTED);
                value.setSingleLine(true);
                value.setPadding(UiKit.dp(this, 8), 0, UiKit.dp(this, 4), 0);
                analogValues.add(value);
                UiKit.addTableRow(this, analogTable, labels[i], value, i % 2 == 1);
            }
            form.addView(UiKit.sectionLabel(this, "模拟高级参数"));
            form.addView(analogTable, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            Button analogAdvanced = UiKit.outlineButton(this, "完整模拟参数（可写）", UiKit.WARN);
            analogAdvanced.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(ChannelEditActivity.this, AnalogAdvancedActivity.class);
                    i.putExtra("chIndex", chIndex); i.putExtra("alias", originalAlias); startActivity(i);
                }
            });
            form.addView(analogAdvanced, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));        }
        if (chType != 1) {
            Button manageGroups = UiKit.outlineButton(this, "接收组管理 / 查看成员", UiKit.ACCENT);
            manageGroups.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new android.content.Intent(ChannelEditActivity.this, RxGroupActivity.class));
                }
            });
            form.addView(manageGroups, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            Button advanced = UiKit.outlineButton(this, "完整数字参数（高级）", UiKit.PRIMARY);
            advanced.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(ChannelEditActivity.this, DigitalAdvancedActivity.class);
                    i.putExtra("chIndex", chIndex);

                    i.putExtra("alias", originalAlias);
                    i.putExtra("zoneId", zoneId);
                    i.putExtra("position", position);
                    startActivity(i);
                }
            });
            form.addView(advanced, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        status = UiKit.status(this);
        root.addView(status);

        LinearLayout buttons = UiKit.row(this);
        Button restore = UiKit.outlineButton(this, "恢复上次写入前", UiKit.WARN);
        restore.setVisibility(View.GONE);
        restore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { restoreLastSnapshot(); }
        });
        buttons.addView(restore, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button setCurrent = UiKit.outlineButton(this, "设为当前", UiKit.PRIMARY);
        setCurrent.setVisibility(View.GONE);
        setCurrent.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setAsCurrent(); }
        });
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        setLp.setMargins(UiKit.dp(this, 6), 0, 0, 0);
        buttons.addView(setCurrent, setLp);
        root.addView(buttons);

        saveButton = UiKit.button(this, "保存到工作区（暂不写设备）", UiKit.OK);
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmSave(); }
        });
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.setMargins(0, UiKit.dp(this, 5), 0, 0);
        root.addView(saveButton, saveLp);
        setContentView(root);
    }
    private void loadValues() {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final RcdbWorkspace ws = RcdbWorkspace.get(ChannelEditActivity.this);
                    final RcdbChannel p = RcdbChannel.fromTable(chType == 1 ? ws.analogTable() : ws.digitalTable(), chIndex, chType != 1);
                    Dsp labelDsp = null;
                    try { labelDsp = Dsp.connect(); } catch (Throwable ignored) { }
                    final long tx = p.getLong("TXFrequency");
                    final long rx = p.getLong("RXFrequency");
                    final int pw = p.getInt("PowerLevel");
                    final int cc = chType == 1 ? 0 : p.getInt("ColorCode");
                    final int slot = chType == 1 ? 0 : p.getInt("SlotOperation");
                    final int contact = chType == 1 ? 0 : p.getInt("TXContactsID");
                    final int group = chType == 1 ? 0 : p.getInt("RXGroupList");
                    final int callType = chType == 1 ? 0 : p.getInt("CallType");
                    final int squelch = chType == 1 ? p.getInt("CarrierSquelchLevel") : 0;
                    List<String[]> contactRows = new ArrayList<>();
                    List<Object> groupRows = new ArrayList<>();
                    if (chType != 1 && labelDsp != null) {
                        try { contactRows = labelDsp.contacts(); } catch (Throwable ignored) { }
                        try { groupRows = labelDsp.rxGroups(); } catch (Throwable ignored) { }
                    }
                    final List<String[]> contactsFinal = contactRows;
                    final List<Object> groupsFinal = groupRows;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            origTx = tx;
                            origRx = rx;
                            origPower = pw;
                            origCc = cc;
                            origSlot = slot;
                            origContact = contact;
                            origGroup = group;
                            origCallType = callType;
                            origSquelch = squelch;
                            String a = p.getString("ChannelAlias");
                            if (a.length() > 0) {
                                originalAlias = a;
                                aliasInput.setText(a);
                            }
                            txInput.setText(fmtHzEditable(tx));
                            rxInput.setText(fmtHzEditable(rx));
                            powerSpinner.setSelection(clamp(pw, 0, 2));
                            if (ccSpinner != null) ccSpinner.setSelection(clamp(cc, 0, 15));
                            if (slotSpinner != null) slotSpinner.setSelection(clamp(slot, 0, 2));
                            if (callTypeSpinner != null) callTypeSpinner.setSelection(clamp(callType, 0, 2));
                            if (chType != 1) populateDigitalChoices(contactsFinal, groupsFinal, contact, group);
                            if (squelchInput != null) squelchInput.setText(String.valueOf(squelch));
                            if (chType == 1) populateAnalogAdvanced(p);
                            details.setText("信道索引 " + chIndex + " · 类型 " + (chType == 1 ? "模拟" : "数字")
                                    + " · 区域索引 " + zoneId);
                            status.setText("已从工作区 RCDB 读取。保存只修改工作区，最终统一写入设备。");
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            details.setText("参数读取失败");
                            status.setText(MainActivity.shortError(t));
                            saveButton.setEnabled(false);
                        }
                    });
                }
            }
        }, "pdc760-edit-load").start();
    }

    private void populateAnalogAdvanced(RcdbChannel p) {
        if (analogValues.size() < 16) return;
        analogValues.get(0).setText(MainActivity.toneName(p.toneType(true), p.toneValue(true)));
        analogValues.get(1).setText(MainActivity.toneName(p.toneType(false), p.toneValue(false)));
        analogValues.get(2).setText(String.valueOf(p.getInt("ChannelSpacing")));
        analogValues.get(3).setText(String.valueOf(p.getInt("RXSquelchMode")));
        analogValues.get(4).setText(String.valueOf(p.getInt("CarrierSquelchLevel")));
        analogValues.get(5).setText(String.valueOf(p.getInt("TXAdmit")));
        analogValues.get(6).setText(p.txTimeoutSeconds()+" 秒");
        analogValues.get(7).setText(String.valueOf(p.getInt("TOTPreAlertTime")));
        analogValues.get(8).setText(String.valueOf(p.getInt("TOTReKeyTime")));
        analogValues.get(9).setText(String.valueOf(p.getInt("TOTResetTime")));
        analogValues.get(10).setText("—");
        analogValues.get(11).setText(String.valueOf(p.getInt("TalkAround")));
        analogValues.get(12).setText(String.valueOf(p.getInt("Compandor")));
        analogValues.get(13).setText(String.valueOf(p.getInt("Scrambler")));
        analogValues.get(14).setText("—");
        analogValues.get(15).setText(String.valueOf(p.getInt("CTCSTailRevert")));
    }
    private void populateDigitalChoices(List<String[]> contacts, List<Object> groups, int currentContact, int currentGroup) {
        contactIds.clear();
        List<String> contactNames = new ArrayList<>();
        contactIds.add(0);
        contactNames.add("不使用联系人");
        int contactSelection = 0;
        for (String[] c : contacts) {
            int id = parseInt(c[0], 0);
            int type = parseInt(c[2], 0);
            contactIds.add(id);
            contactNames.add(c[1] + "  ·  " + id + (type == 1 ? "  [组呼]" : "  [个呼]"));
            if (id == currentContact) contactSelection = contactIds.size() - 1;
        }
        if (contactSelection == 0 && currentContact != 0) {
            contactIds.add(currentContact);
            contactNames.add("保留当前联系人 " + currentContact);
            contactSelection = contactIds.size() - 1;
        }
        ArrayAdapter<String> ca = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, contactNames);
        ca.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        contactSpinner.setAdapter(ca);
        contactSpinner.setSelection(contactSelection);

        rxGroupIds.clear();
        List<String> groupNames = new ArrayList<>();
        rxGroupIds.add(0);
        groupNames.add("不使用接收组");
        int groupSelection = 0;
        for (int i = 0; i < groups.size(); i++) {
            Object g = groups.get(i);
            int id = Dsp.gi(g, "rxGroupId");
            String name = Dsp.gs(g, "rxGroupName");
            rxGroupIds.add(id);
            groupNames.add(name + "  ·  ID " + id);
            if (id == currentGroup || i == currentGroup || (i + 1) == currentGroup) groupSelection = i + 1;
        }
        if (groupSelection == 0 && currentGroup != 0) {
            rxGroupIds.add(currentGroup);
            groupNames.add("保留当前接收组 " + currentGroup);
            groupSelection = rxGroupIds.size() - 1;
        }
        ArrayAdapter<String> ga = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, groupNames);
        ga.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        rxGroupSpinner.setAdapter(ga);
        rxGroupSpinner.setSelection(groupSelection);
    }

    private int selectedContactId() {
        int pos = contactSpinner == null ? 0 : contactSpinner.getSelectedItemPosition();
        return pos >= 0 && pos < contactIds.size() ? contactIds.get(pos) : origContact;
    }

    private int selectedRxGroupId() {
        int pos = rxGroupSpinner == null ? 0 : rxGroupSpinner.getSelectedItemPosition();
        return pos >= 0 && pos < rxGroupIds.size() ? rxGroupIds.get(pos) : origGroup;
    }
    private void confirmSave() {
        final long tx = Dsp.mhz2hz(txInput.getText().toString());
        final long rx = Dsp.mhz2hz(rxInput.getText().toString());
        if (tx <= 0 || rx <= 0) {
            status.setText("频率格式错误，请输入 MHz，例如 438.500000");
            return;
        }
        final int power = powerSpinner.getSelectedItemPosition();
        final int cc = ccSpinner == null ? origCc : ccSpinner.getSelectedItemPosition();
        final int slot = slotSpinner == null ? origSlot : slotSpinner.getSelectedItemPosition();
        final int callType = callTypeSpinner == null ? origCallType : callTypeSpinner.getSelectedItemPosition();
        final int contact = contactSpinner == null ? origContact : selectedContactId();
        final int group = rxGroupSpinner == null ? origGroup : selectedRxGroupId();
        final int squelch = squelchInput == null ? origSquelch : parseInt(squelchInput.getText().toString(), origSquelch);
        final String alias = ChineseText.toDevice(aliasInput.getText().toString());
        if (alias.length() == 0) {
            status.setText("信道名称不能为空");
            return;
        }
        if (contact < 0 || group < 0 || squelch < 0) {
            status.setText("联系人、组列表和静噪不能为负数");
            return;
        }
        String slotName = slot == 0 ? "时隙 1" : slot == 1 ? "时隙 2" : "伪集群";
        String msg = "只保存到本机 RCDB 工作区，不会立即写设备。\n\nTX " + MainActivity.fmtHz(tx) + " MHz\nRX " + MainActivity.fmtHz(rx) + " MHz"
                + "\n功率 " + powerName(power);
        if (chType != 1) msg += "\n色码 " + cc + " · " + slotName + "\n联系人 " + contact + " · 组 " + group;
        else msg += "\n静噪 " + squelch;
        new AlertDialog.Builder(this)
                .setTitle("保存到工作区")
                .setMessage(msg)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        save(tx, rx, power, cc, slot, callType, contact, group, squelch, alias);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void save(final long tx, final long rx, final int power, final int cc, final int slot,
                      final int callType, final int contact, final int group, final int squelch, final String alias) {
        saveButton.setEnabled(false);
        status.setText("正在保存到 RCDB 工作区…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    RcdbWorkspace ws=RcdbWorkspace.get(ChannelEditActivity.this);
                    RcdbFile table=chType==1?ws.analogTable():ws.digitalTable();
                    table.setAlias(chIndex,alias);
                    table.setTxHz(chIndex,tx);
                    table.setRxHz(chIndex,rx);
                    if(chType==1){
                        RcdbChannel.setAnalogField(table,chIndex,"PowerLevel",power);
                        RcdbChannel.setAnalogField(table,chIndex,"CarrierSquelchLevel",squelch);
                        ws.saveAnalogChannel(chIndex);
                    }else{
                        RcdbChannel.setDigitalField(table,chIndex,"PowerLevel",power);
                        RcdbChannel.setDigitalField(table,chIndex,"ColorCode",cc);
                        RcdbChannel.setDigitalField(table,chIndex,"SlotOperation",slot);
                        RcdbChannel.setDigitalField(table,chIndex,"CallType",callType);
                        RcdbChannel.setDigitalField(table,chIndex,"TXContactsID",contact);
                        RcdbChannel.setDigitalField(table,chIndex,"RXGroupList",group);
                        ws.saveDigitalChannel(chIndex);
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            android.widget.Toast.makeText(ChannelEditActivity.this,"已保存到工作区，尚未写入设备",android.widget.Toast.LENGTH_SHORT).show();
                            setResult(RESULT_OK);
                            finish();
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            saveButton.setEnabled(true);
                            status.setText("保存到工作区失败: "+MainActivity.shortError(t));
                        }
                    });
                }
            }
        }, "pdc760-workspace-save").start();
    }

    private void restoreLastSnapshot() {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String k = "snapshot_" + chType + "_" + chIndex;
        if (!p.contains(k + "_time")) {
            status.setText("还没有本信道的写入前快照。请先执行一次写入。");
            return;
        }
        long tx = p.getLong(k + "_tx", 0);
        long rx = p.getLong(k + "_rx", 0);
        int power = p.getInt(k + "_power", origPower);
        int cc = p.getInt(k + "_cc", origCc);
        int slot = p.getInt(k + "_slot", origSlot);
        int call = p.getInt(k + "_call", origCallType);
        int contact = p.getInt(k + "_contact", origContact);
        int group = p.getInt(k + "_group", origGroup);
        int squelch = p.getInt(k + "_squelch", origSquelch);
        String alias = p.getString(k + "_alias", originalAlias);
        if (tx <= 0 || rx <= 0) {
            status.setText("快照内容无效，未执行恢复。");
            return;
        }
        restoreMode = true;
        save(tx, rx, power, cc, slot, call, contact, group, squelch, alias);
        restoreMode = false;
    }

    private void setAsCurrent() {
        status.setText("正在切换当前信道…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (dsp == null) dsp = Dsp.connect();
                    final int ret = dsp.setCurrent(zoneId, position);
                    final Object cur = dsp.currentChannel();
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            status.setText("切换返回 " + ret + " · 当前 " + Dsp.gs(cur, "channelAlias"));
                        }
                    });
                } catch (final Throwable t) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("切换失败: " + MainActivity.shortError(t)); }
                    });
                }
            }
        }, "pdc760-edit-set-current").start();
    }

    private void snapshot() {
        SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        String k = "snapshot_" + chType + "_" + chIndex;
        e.putLong(k + "_tx", origTx); e.putLong(k + "_rx", origRx); e.putInt(k + "_power", origPower);
        e.putInt(k + "_cc", origCc); e.putInt(k + "_slot", origSlot); e.putInt(k + "_call", origCallType);
        e.putInt(k + "_contact", origContact); e.putInt(k + "_group", origGroup); e.putInt(k + "_squelch", origSquelch);
        e.putString(k + "_alias", originalAlias); e.putLong(k + "_time", System.currentTimeMillis());
        e.apply();
    }

    private static String fmtHzEditable(long hz) {
        if (hz <= 0) return "";
        return String.format(Locale.US, "%.6f", hz / 1000000.0d);
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return def; }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    private static String powerName(int p) { return p == 0 ? "低" : p == 1 ? "中" : p == 2 ? "高" : String.valueOf(p); }
    private static String safe(String s) { return s == null ? "" : s; }
}






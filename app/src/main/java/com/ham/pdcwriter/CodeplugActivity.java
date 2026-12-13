package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class CodeplugActivity extends SwipeBackActivity implements CodeplugClient.Listener {
    private static final String PREFS = "pdc760_writer";
    private static final String LAST_BACKUP = "last_full_backup";
    private String baseDir;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private CodeplugClient client;
    private TextView status;
    private Button backupButton;
    private Button verifyButton;
    private Button restoreButton;
    private String pendingAction = "";
    private String lastBackup = "";
    private boolean connected;
    private int lastTotal = -1;
    private int lastCurrent = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        lastBackup = getSharedPreferences(PREFS, MODE_PRIVATE).getString(LAST_BACKUP, "");
        File ext = getExternalFilesDir(null);
        File base = new File(ext != null ? ext : getFilesDir(), "ARCH_PDC760_WRITER");
        if (!base.mkdirs() && !base.isDirectory()) base = new File(getFilesDir(), "ARCH_PDC760_WRITER");
        base.mkdirs();
        baseDir = base.getAbsolutePath();
        buildUi();
        client = new CodeplugClient(this, this);
        client.bind();
    }

    private void buildUi() {
        LinearLayout root = UiKit.root(this);
        root.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 8));
        TextView title = UiKit.text(this, "完整配置备份与写频", 22, UiKit.PRIMARY_DARK);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(title);
        TextView hint = UiKit.text(this, "先创建完整配置备份。原样回写用于验证系统写频链路，不改动任何参数。", 12, UiKit.MUTED);
        hint.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 8));
        root.addView(hint);

        backupButton = UiKit.button(this, "立即创建完整备份", UiKit.PRIMARY);
        backupButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmBackup(); }
        });
        root.addView(backupButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        verifyButton = UiKit.outlineButton(this, "校验写频链路（原样回写）", UiKit.ACCENT);
        verifyButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmVerify(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, UiKit.dp(this, 7), 0, 0);
        root.addView(verifyButton, lp);

        restoreButton = UiKit.outlineButton(this, "恢复上次完整备份", UiKit.WARN);
        restoreButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { confirmRestore(); }
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(0, UiKit.dp(this, 7), 0, 0);
        root.addView(restoreButton, lp2);

        TextView note = UiKit.text(this, "写频期间请保持电量充足并连接稳定电源。完整备份保存在应用专属目录 ARCH_PDC760_WRITER/backups。", 11, UiKit.MUTED);
        note.setPadding(0, UiKit.dp(this, 12), 0, 0);
        root.addView(note);

        status = UiKit.status(this);
        status.setText(connected ? "系统写频服务已连接" : "正在连接系统写频服务…");
        root.addView(status, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    private void confirmBackup() {
        new AlertDialog.Builder(this).setTitle("创建完整备份")
                .setMessage("将读取设备全部配置并保存到本机，过程只读，不会修改设备。继续？")
                .setPositiveButton("开始备份", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { startBackup(); }
                }).setNegativeButton("取消", null).show();
    }

    private void startBackup() {
        if (!connected || !pendingAction.isEmpty()) return;
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        final String path = baseDir + "/backups/" + stamp;
        File dir = new File(path);
        if (!dir.mkdirs() && !dir.isDirectory()) {
            status.setText("无法创建备份目录，请检查存储权限。");
            return;
        }
        pendingAction = "backup";
        setBusy(true, "正在创建完整备份，请稍候…");
        CodeplugClient.startExternalBackup(this, path);
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if ("backup".equals(pendingAction)) {
                    pendingAction = "";
                    setBusy(false, "备份超时。请确认设备正常工作后重试。");
                }
            }
        }, 90000);
    }

    private void confirmVerify() {
        if (!hasBackup()) return;
        new AlertDialog.Builder(this).setTitle("原样回写校验")
                .setMessage("设备将进入写频模式并原样写回刚创建的完整备份。不会改变参数，但会短暂停止对讲。继续？")
                .setPositiveButton("开始校验", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { writeBackup(lastBackup, "verify"); }
                }).setNegativeButton("取消", null).show();
    }

    private void confirmRestore() {
        if (!hasBackup()) return;
        new AlertDialog.Builder(this).setTitle("恢复完整备份")
                .setMessage("将把完整备份写回设备，设备可能短暂停止并重新加载配置。继续？")
                .setPositiveButton("恢复", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { writeBackup(lastBackup, "restore"); }
                }).setNegativeButton("取消", null).show();
    }

    private boolean hasBackup() {
        if (lastBackup == null || lastBackup.isEmpty()) {
            status.setText("还没有完整备份，请先创建设备备份。");
            return false;
        }
        File f = new File(lastBackup);
        if (!f.isDirectory()) {
            status.setText("上次备份目录不存在，请重新创建完整备份。");
            return false;
        }
        return true;
    }

    private void writeBackup(final String backupPath, final String action) {
        if (!connected || !pendingAction.isEmpty()) return;
        pendingAction = action;
        setBusy(true, "正在准备原样写频数据…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File source = new File(backupPath, "DMR");
                    if (!source.isDirectory()) throw new Exception("备份中缺少 DMR 配置目录");
                    String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
                    File folder = new File(baseDir + "/write/" + stamp);
                    RcdbFile.copyTree(source, folder);
                    if (!new File(folder, "DMR_C_AChannel").isFile()) throw new Exception("备份中缺少模拟信道表");
                    runOnUiThread(new Runnable() {
                        @Override public void run() { status.setText("正在进入写频模式，请勿操作设备…"); }
                    });
                    client.programFolder(folder.getAbsolutePath());
                } catch (final Throwable t) {
                    finishWithError("写频准备失败：" + MainActivity.shortError(t));
                }
            }
        }, "pdc760-codeplug-write").start();
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (!pendingAction.isEmpty()) finishWithError("写频操作超时，请重新读取设备状态。");
            }
        }, 180000);
    }

    private void setBusy(boolean busy, String message) {
        backupButton.setEnabled(!busy && connected);
        verifyButton.setEnabled(!busy && connected && !lastBackup.isEmpty());
        restoreButton.setEnabled(!busy && connected && !lastBackup.isEmpty());
        if (message != null) status.setText(message);
    }

    private void finishWithError(String message) {
        pendingAction = "";
        setBusy(false, message);
    }

    @Override public void onConnected() {
        connected = true;
        runOnUiThread(new Runnable() {
            @Override public void run() { setBusy(false, "系统写频服务已连接，可以备份或校验。"); }
        });
    }

    @Override public void onCallback(final int type, final String message, final int total, final int current) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (type == 2 && "backup".equals(pendingAction)) {
                    pendingAction = "";
                    lastBackup = message != null && !message.isEmpty() ? message : findLatestBackup();
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(LAST_BACKUP, lastBackup).apply();
                    setBusy(false, "完整备份完成：" + lastBackup);
                } else if (type == 3 && "backup".equals(pendingAction)) {
                    finishWithError("完整备份失败：" + (message == null ? "" : message));
                } else if (type == 48 || type == 45 || type == 49 || type == 21 || type == 8) {
                    lastTotal = total; lastCurrent = current;
            status.setText("正在写频 " + (current > 0 && total > 0 ? current + "/" + total : "…"));
                } else if (type == 50 || type == 44) {
                    pendingAction = "";
                    setBusy(false, "原样回写完成，设备配置已重新加载。写入文件 " + Math.max(0, lastTotal));
                } else if (type == 47 || type == 51 || type == 52 || type == 7 || type == 12 || type == 25) {
                    finishWithError("写频失败，类型 " + type + (message == null || message.isEmpty() ? "" : "：" + message));
                }
            }
        });
    }

    private String findLatestBackup() {
        File dir = new File(baseDir + "/backups");
        File[] all = dir.listFiles();
        if (all == null) return "";
        File best = null;
        for (File f : all) if (f.isDirectory() && (best == null || f.lastModified() > best.lastModified())) best = f;
        return best == null ? "" : best.getAbsolutePath();
    }

    @Override public void onError(final String message) {
        runOnUiThread(new Runnable() {
            @Override public void run() { finishWithError(message); }
        });
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (client != null) client.close();
        super.onDestroy();
    }
}







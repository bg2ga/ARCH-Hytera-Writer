package com.ham.pdcwriter;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;

public class CodeplugClient {
    public interface Listener {
        void onConnected();
        void onCallback(int type, String message, int total, int current);
        void onError(String message);
    }

    private static final String PKG = "com.hytera.programming";
    private static final String SERVICE = PKG + ".service.ProgrammingService";
    private static final String CALLBACK = "com.hytera.programming.action_programming_callback";
    private static final String BACKUP_DONE = "com.hytera.action.BACKUP_RCDB_COMPLETED";
    private static final String DESCRIPTOR = "com.hytera.programming.aidl.IProgrammingService";

    private final Context context;
    private final Listener listener;
    private IBinder binder;
    private boolean connected;
    private boolean receiverRegistered;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (BACKUP_DONE.equals(i.getAction())) {
                boolean ok = i.getBooleanExtra("result", false);
                listener.onCallback(ok ? 2 : 3, safe(i.getStringExtra("data")), -1, -1);
                return;
            }
            listener.onCallback(i.getIntExtra("type", -1), ChineseText.clean(safe(i.getStringExtra("message"))),
                    i.getIntExtra("total", -1), i.getIntExtra("current", -1));
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
            binder = service;
            connected = true;
            listener.onConnected();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            binder = null;
            connected = false;
            listener.onError("系统写频服务已断开");
        }
    };

    public CodeplugClient(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        IntentFilter filter = new IntentFilter(CALLBACK);
        filter.addAction(BACKUP_DONE);
        context.registerReceiver(receiver, filter);
        receiverRegistered = true;
    }

    public void bind() {
        if (connected) {
            listener.onConnected();
            return;
        }
        Intent intent = new Intent().setComponent(new ComponentName(PKG, SERVICE));
        try {
            boolean ok = context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
            if (!ok) listener.onError("无法连接系统写频服务");
        } catch (Throwable t) {
            listener.onError("连接系统写频服务失败：" + MainActivity.shortError(t));
        }
    }

    public void close() {
        if (receiverRegistered) {
            try { context.unregisterReceiver(receiver); } catch (Throwable ignored) { }
            receiverRegistered = false;
        }
        if (connected) {
            try { context.unbindService(connection); } catch (Throwable ignored) { }
        }
        connected = false;
        binder = null;
    }

    public static void startExternalBackup(Context context, String path) {
        Intent intent = new Intent("com.hytera.action.BACKUP_RCDB");
        intent.setComponent(new ComponentName(PKG, PKG + ".receiver.BackupReceiver"));
        intent.putExtra("data", path);
        intent.putExtra("filter", true);
        context.sendBroadcast(intent);
    }

    public String getRcdbVersion() throws Exception {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            transact(8, data, reply);
            reply.readException();
            return reply.readString();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    public void readBackupInternal() throws Exception { callNoArg(1); }
    public void programFolder(String folder) throws Exception { callString(12, folder); }
    public void rollback() throws Exception { callNoArg(7); }
    public void deleteBackup() throws Exception { callNoArg(5); }
    public void reboot() throws Exception { callNoArg(6); }

    private void callNoArg(int code) throws Exception {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            transact(code, data, reply);
            reply.readException();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private void callString(int code, String value) throws Exception {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeString(value);
            transact(code, data, reply);
            reply.readException();
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private void transact(int code, Parcel data, Parcel reply) throws Exception {
        if (binder == null || !binder.isBinderAlive()) throw new Exception("系统写频服务未连接");
        if (!binder.transact(code, data, reply, 0)) throw new Exception("系统写频服务拒绝操作 " + code);
    }

    private static String safe(String s) { return s == null ? "" : s; }
}






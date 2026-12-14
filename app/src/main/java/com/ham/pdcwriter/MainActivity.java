package com.ham.pdcwriter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements CodeplugClient.Listener {
    private static final int REQ_EDIT=7001;
    private static final int REQ_MORE=7002;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final List<Integer> zones=new ArrayList<>();
    private final List<ChannelRow> channels=new ArrayList<>();
    private RcdbWorkspace workspace;
    private Spinner zoneSpinner;
    private ListView channelList;
    private TextView workspaceCard;
    private TextView status;
    private android.widget.ProgressBar progressBar;
    private TextView progressText;
    private LinearLayout progressRow;
    private Runnable backupProgressPoller;
    private File progressFolder;
    private String progressLabel="";
    private int expectedBackupFiles=96;
    private ChannelAdapter adapter;
    private Button reloadButton;
    private Button writeButton;
    private Updater updater;
    private CodeplugClient programming;
    private boolean loading;
    private boolean connected;
    private int selectedZone=-1;
    private String pendingAction="";
    private String prewriteBackup="";
    private String readBackup="";
    private File restoreFolder;
    private String interruptedBackup="";

    static final class ChannelRow {
        int zoneIndex,position,channelIndex,channelType;
        String alias,detail,preview;
        long tx,rx;
        boolean dirty;
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        workspace=RcdbWorkspace.get(this);
        buildUi();
        updater=new Updater(this); updater.check(true,null);
        programming=new CodeplugClient(this,this); programming.bind();
        if(workspace.isLoaded()){
            channelList.setEnabled(true); zoneSpinner.setEnabled(true);
            rebuildZones(); updateWorkspaceCard();
        }
        handler.postDelayed(new Runnable(){public void run(){checkInterruptedWrite();}},800);
    }

    private void buildUi(){
        LinearLayout root=UiKit.root(this); root.setPadding(UiKit.dp(this,8),UiKit.dp(this,5),UiKit.dp(this,8),UiKit.dp(this,5));
        LinearLayout heading=UiKit.row(this);
        ImageView icon=new ImageView(this);icon.setImageResource(R.mipmap.ic_launcher);heading.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(this,38),UiKit.dp(this,38)));
        TextView title=UiKit.text(this,"ARCH-海能达助手",19,UiKit.PRIMARY_DARK);title.setTypeface(Typeface.DEFAULT_BOLD);title.setPadding(UiKit.dp(this,7),0,0,0);heading.addView(title,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        TextView badge=UiKit.text(this,"版本说明",10,UiKit.ACCENT);badge.setTypeface(Typeface.DEFAULT_BOLD);badge.setGravity(Gravity.CENTER);badge.setBackground(UiKit.rounded(Color.rgb(231,248,251),8,this));badge.setPadding(UiKit.dp(this,6),UiKit.dp(this,3),UiKit.dp(this,6),UiKit.dp(this,3));badge.setOnClickListener(new View.OnClickListener(){public void onClick(View v){showVersionDialog();}});heading.addView(badge);root.addView(heading);
        LinearLayout info=UiKit.row(this);info.setBackground(UiKit.rounded(Color.WHITE,8,this));info.setPadding(UiKit.dp(this,7),0,UiKit.dp(this,4),0);
        workspaceCard=UiKit.text(this,"RCDB 未读取",10.5f,UiKit.PRIMARY_DARK);workspaceCard.setSingleLine(true);workspaceCard.setEllipsize(TextUtils.TruncateAt.END);info.addView(workspaceCard,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,UiKit.dp(this,30)));root.addView(info,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,UiKit.dp(this,30)));
        LinearLayout manage=UiKit.row(this);TextView zoneLabel=UiKit.text(this,"区域",10.5f,UiKit.MUTED);zoneLabel.setTypeface(Typeface.DEFAULT_BOLD);zoneLabel.setGravity(Gravity.CENTER);zoneLabel.setOnClickListener(new View.OnClickListener(){public void onClick(View v){showAreaManager();}});manage.addView(zoneLabel,new LinearLayout.LayoutParams(UiKit.dp(this,32),UiKit.dp(this,34)));zoneSpinner=new Spinner(this);zoneSpinner.setEnabled(false);zoneSpinner.setOnLongClickListener(new View.OnLongClickListener(){public boolean onLongClick(View v){showAreaManager();return true;}});manage.addView(zoneSpinner,new LinearLayout.LayoutParams(0,UiKit.dp(this,34),2.1f));Button addChannel=compactButton("新增信道",UiKit.ACCENT);addChannel.setOnClickListener(new View.OnClickListener(){public void onClick(View v){showAddChannel();}});addButton(manage,addChannel,3);Button contacts=compactButton("联系人",UiKit.PRIMARY);contacts.setOnClickListener(new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(MainActivity.this,ContactsManagerActivity.class));}});addButton(manage,contacts,3);Button scans=compactButton("扫描组",UiKit.PRIMARY);scans.setOnClickListener(new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(MainActivity.this,ScanGroupActivity.class));}});addButton(manage,scans,3);Button moreButton=compactButton("更多",UiKit.PRIMARY_DARK);moreButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){startActivityForResult(new Intent(MainActivity.this,MoreActivity.class),REQ_MORE);}});addButton(manage,moreButton,3);LinearLayout.LayoutParams manageLp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,UiKit.dp(this,34));manageLp.setMargins(0,UiKit.dp(this,3),0,UiKit.dp(this,2));root.addView(manage,manageLp);
        LinearLayout tableTitle=UiKit.row(this);TextView section=UiKit.sectionLabel(this,"工作区信道表");section.setTextSize(12);section.setPadding(UiKit.dp(this,2),UiKit.dp(this,3),UiKit.dp(this,2),UiKit.dp(this,2));tableTitle.addView(section,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));tableTitle.addView(UiKit.text(this,"点按编辑 · 长按删除",9.5f,UiKit.MUTED));root.addView(tableTitle);
        LinearLayout header=UiKit.row(this);header.setBackground(UiKit.rounded(UiKit.TABLE_HEADER,7,this));header.addView(headerCell("信道名称"),new LinearLayout.LayoutParams(0,UiKit.dp(this,29),1.25f));header.addView(headerCell("收发频率 / 模式"),new LinearLayout.LayoutParams(0,UiKit.dp(this,29),2f));root.addView(header);
        channelList=new ListView(this);channelList.setDivider(new android.graphics.drawable.ColorDrawable(UiKit.LINE));channelList.setDividerHeight(1);channelList.setCacheColorHint(Color.TRANSPARENT);channelList.setBackgroundColor(Color.WHITE);channelList.setPadding(UiKit.dp(this,3),0,UiKit.dp(this,3),0);channelList.setClipToPadding(false);adapter=new ChannelAdapter();channelList.setAdapter(adapter);channelList.setOnItemClickListener(new AdapterView.OnItemClickListener(){public void onItemClick(AdapterView<?> p,View v,int pos,long id){openChannel(channels.get(pos));}});channelList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener(){public boolean onItemLongClick(AdapterView<?> p,View v,int pos,long id){confirmDeleteChannel(channels.get(pos));return true;}});channelList.setEnabled(false);root.addView(channelList,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        status=UiKit.status(this);status.setVisibility(View.GONE);root.addView(status,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        progressRow=UiKit.row(this);progressRow.setTag("rcdb-progress-row");progressRow.setVisibility(View.GONE);progressBar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressBar.setMax(100);progressBar.setProgress(0);progressBar.setIndeterminate(false);progressRow.addView(progressBar,new LinearLayout.LayoutParams(0,UiKit.dp(this,24),1));progressText=UiKit.text(this,"0%",10.5f,UiKit.PRIMARY);progressText.setTypeface(Typeface.DEFAULT_BOLD);progressText.setGravity(Gravity.CENTER);progressRow.addView(progressText,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,24)));root.addView(progressRow,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,UiKit.dp(this,24)));
        LinearLayout actions=UiKit.row(this);reloadButton=UiKit.button(this,"设备读取",UiKit.OK);reloadButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){confirmReload();}});actions.addView(reloadButton,new LinearLayout.LayoutParams(0,UiKit.dp(this,46),1));writeButton=UiKit.button(this,"写入重启",UiKit.DANGER);writeButton.setEnabled(false);writeButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){confirmWrite();}});LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(0,UiKit.dp(this,46),1);wlp.setMargins(UiKit.dp(this,7),0,0,0);actions.addView(writeButton,wlp);root.addView(actions);setContentView(root);
    }
    private Button compactButton(String text,int color){Button b=UiKit.outlineButton(this,text,color);b.setTextSize(9.2f);b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);return b;}
    private void addButton(LinearLayout row,Button b,int margin){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,UiKit.dp(this,34),0.9f);lp.setMargins(UiKit.dp(this,margin),0,0,0);row.addView(b,lp);}

    private TextView headerCell(String text){
        TextView v=UiKit.text(this,text,10,Color.WHITE); v.setTypeface(Typeface.DEFAULT_BOLD); v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(UiKit.dp(this,5),0,UiKit.dp(this,3),0); return v;
    }

    private void loadWorkspaceFromDevice(final boolean userRequested){
        if(loading||!pendingAction.isEmpty())return;
        if(!connected){status.setVisibility(View.VISIBLE);status.setText("系统写频服务尚未连接，请稍后再试。");return;}
        loading=true; reloadButton.setEnabled(false); writeButton.setEnabled(false); channelList.setEnabled(false); zoneSpinner.setEnabled(false);
        File ext=getExternalFilesDir(null); File base=new File(ext!=null?ext:getFilesDir(),"ARCH_PDC760_WRITER/backups");
        String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
        readBackup=new File(base,"read-"+stamp).getAbsolutePath();
        File dir=new File(readBackup); if(!dir.mkdirs()&&!dir.isDirectory()){loading=false;status.setVisibility(View.VISIBLE);status.setText("无法创建 RCDB 读取目录");return;}
        pendingAction="read"; status.setVisibility(View.VISIBLE); status.setVisibility(View.VISIBLE);status.setText("正在读取设备全部 RCDB 文件…"); startBackupProgress(new File(readBackup,"DMR"),"读取 RCDB");
        CodeplugClient.startExternalBackup(this,readBackup);
        handler.postDelayed(new Runnable(){public void run(){if("read".equals(pendingAction))failRead("读取设备 RCDB 超时");}},90000);
    }

    private void finishRead(final String folder){
        loading=true; status.setVisibility(View.VISIBLE);status.setVisibility(View.VISIBLE);status.setText("正在装载 RCDB 工作区…");
        new Thread(new Runnable(){public void run(){
            try{
                File sourceDmr=new File(folder,"DMR"); int actualFiles=countFiles(sourceDmr); if(actualFiles>0)getSharedPreferences("pdc760_writer",MODE_PRIVATE).edit().putInt("expected_rcdb_files",actualFiles).apply();
                RcdbBackupManager.ensureOriginal(MainActivity.this,sourceDmr);
                workspace.loadFromDirectory(sourceDmr);
                RcdbBackupManager.cleanupReadTemp(new File(folder));
                runOnUiThread(new Runnable(){public void run(){
                    pendingAction=""; loading=false; reloadButton.setEnabled(true); channelList.setEnabled(true); zoneSpinner.setEnabled(true);
                    rebuildZones(); updateProgress("RCDB 读取完成",1,1); hideProgressDelayed(); status.setVisibility(View.GONE); updateWorkspaceCard();
                }});
            }catch(final Throwable t){runOnUiThread(new Runnable(){public void run(){failRead("装载 RCDB 失败："+shortError(t));}});}
        }},"pdc760-workspace-load").start();
    }

    private void failRead(String msg){pendingAction="";loading=false;hideProgress();reloadButton.setEnabled(true);channelList.setEnabled(workspace.isLoaded());zoneSpinner.setEnabled(workspace.isLoaded());workspaceCard.setText(workspace.isLoaded()?"RCDB 工作区已读取":"RCDB 工作区  读取失败");status.setVisibility(View.VISIBLE);status.setText(msg);updateWorkspaceCard();}

    private void rebuildZones(){
        try{
            int old=selectedZone;
            zones.clear(); int n=workspace.zoneCount();
            for(int i=0;i<n;i++)zones.add(i);
            List<String> labels=new ArrayList<>();
            for(int i:zones)labels.add(workspace.zoneAlias(i));
            labels.add("＋ 新增区域");
            ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);
            a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); zoneSpinner.setAdapter(a);
            selectedZone=old>=0&&old<zones.size()?old:0; zoneSpinner.setSelection(selectedZone);
            zoneSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(pos<zones.size()){selectedZone=pos;loadChannels(pos);}else{showAddZoneDialog();zoneSpinner.setSelection(selectedZone);}}
                public void onNothingSelected(AdapterView<?> p){}
            });
            if(!zones.isEmpty())loadChannels(selectedZone);
        }catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("区域读取失败："+shortError(t));}
    }

    private void loadChannels(int zoneIndex){
        if(!workspace.isLoaded()||zoneIndex<0||zoneIndex>=zones.size())return;
        try{
            RcdbFile digital=workspace.digitalTable(), analog=workspace.analogTable();
            List<RcdbWorkspace.Member> members=workspace.zoneMembers(zoneIndex);
            List<ChannelRow> loaded=new ArrayList<>();
            for(int pos=0;pos<members.size();pos++){
                RcdbWorkspace.Member m=members.get(pos);
                ChannelRow r=new ChannelRow(); r.zoneIndex=zoneIndex; r.position=pos; r.channelIndex=m.channelIndex; r.channelType=m.channelType;
                RcdbChannel c=RcdbChannel.fromTable(m.channelType==1?analog:digital,m.channelIndex,m.channelType!=1);
                r.alias=c.getString("ChannelAlias"); r.tx=c.getLong("TXFrequency"); r.rx=c.getLong("RXFrequency");
                r.dirty=workspace.isChannelDirty(m.channelType,m.channelIndex);
                if(m.channelType==1){
                    r.detail="模拟  R "+fmtHz(r.rx)+"  T "+fmtHz(r.tx)+"\nRX "+RcdbFile.toneName(c.toneType(true),c.toneValue(true))+"   TX "+RcdbFile.toneName(c.toneType(false),c.toneValue(false));
                }else{
                    int slot=c.getInt("SlotOperation");
                    r.detail="数字  R "+fmtHz(r.rx)+"  T "+fmtHz(r.tx)+"\nCC "+c.getInt("ColorCode")+"   "+(slot==0?"时隙 1":slot==1?"时隙 2":"伪集群")+"   功率 "+powerName(c.getInt("PowerLevel"));
                }
                r.preview=(r.dirty?"● ":(m.channelType==1?"◇ ":"◆ "))+r.alias+"\n"+r.detail;
                loaded.add(r);
            }
            channels.clear();channels.addAll(loaded);adapter.notifyDataSetChanged();updateWorkspaceCard();
        }catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("信道读取失败："+shortError(t));}
    }

    private void openChannel(ChannelRow row){
        Intent i=new Intent(this,row.channelType==1?AnalogAdvancedActivity.class:DigitalAdvancedActivity.class);
        i.putExtra("zoneId",row.zoneIndex); i.putExtra("position",row.position);
        i.putExtra("chIndex",row.channelIndex); i.putExtra("chType",row.channelType); i.putExtra("alias",row.alias);
        startActivityForResult(i,REQ_EDIT);
    }

    private void updateWorkspaceCard(){
        try{
            int d=workspace.digitalTable().count(),a=workspace.analogTable().count();
            workspaceCard.setText("RCDB 已读取 | 数字 "+d+" | 模拟 "+a+" | 区域 "+workspace.zoneCount()+" | 修改 "+workspace.editCount());
            writeButton.setEnabled(workspace.isLoaded()&&!loading);
        }catch(Throwable ignored){writeButton.setEnabled(false);}
    }

    private void confirmReload(){
        if(!workspace.isDirty()){loadWorkspaceFromDevice(true);return;}
        new AlertDialog.Builder(this).setTitle("重新读取 RCDB")
            .setMessage("当前工作区有 "+workspace.editCount()+" 个未写入修改。\n重新读取设备会丢弃这些修改，继续？")
            .setPositiveButton("丢弃并重读",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){loadWorkspaceFromDevice(true);}})
            .setNegativeButton("取消",null).show();
    }

    private void confirmWrite(){
        if(!workspace.isLoaded()){status.setVisibility(View.VISIBLE);status.setText("请先完成设备读取。");return;}
        if(!connected){status.setVisibility(View.VISIBLE);status.setText("系统写频服务尚未连接，请稍后再试。");return;}
        String edits=workspace.editCount()==0?"工作区没有信道修改，将把当前工作区原样写入设备。":"工作区共有 "+workspace.editCount()+" 个已修改信道。";
        new AlertDialog.Builder(this).setTitle("写入设备")
            .setMessage(edits+"\n\n将先备份设备原配置，再一次性写入整个 RCDB，最后重启设备。")
            .setPositiveButton("开始写入",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){startUnifiedWrite();}})
            .setNegativeButton("取消",null).show();
    }

    private void startUnifiedWrite(){
        if(!pendingAction.isEmpty())return;
        try{workspace.saveAllTables();}catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("整理工作区失败："+shortError(t));return;}
        String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
        File ext=getExternalFilesDir(null); File base=new File(ext!=null?ext:getFilesDir(),"ARCH_PDC760_WRITER/backups");
        prewriteBackup=new File(base,"prewrite-"+stamp).getAbsolutePath();
        File dir=new File(prewriteBackup); if(!dir.mkdirs()&&!dir.isDirectory()){status.setVisibility(View.VISIBLE);status.setText("无法创建写入前备份目录");return;}
        pendingAction="backup"; setButtons(false); status.setVisibility(View.VISIBLE); status.setVisibility(View.VISIBLE);status.setText("正在备份设备当前完整 RCDB…"); startBackupProgress(new File(prewriteBackup,"DMR"),"写入前备份");
        CodeplugClient.startExternalBackup(this,prewriteBackup);
        handler.postDelayed(new Runnable(){public void run(){if("backup".equals(pendingAction))failWrite("写入前备份超时");}},90000);
    }

    private void programWorkspace(){
        stopBackupProgress(); pendingAction="write"; status.setVisibility(View.VISIBLE);status.setVisibility(View.VISIBLE);status.setText("正在一次性写入全部 RCDB，请勿操作设备…"); showProgress("正在写入 RCDB…",0,1);
        RcdbBackupManager.trim(this);
        writeInterruptedMarker(prewriteBackup);
        try{programming.programFolder(workspace.dmrDir().getAbsolutePath());}
        catch(Throwable t){failWrite("启动写频失败："+shortError(t));return;}
        handler.postDelayed(new Runnable(){public void run(){if("write".equals(pendingAction))failWrite("写频操作超时");}},180000);
    }

    private void setButtons(boolean enabled){reloadButton.setEnabled(enabled);writeButton.setEnabled(enabled&&workspace.isLoaded());}
    private void failWrite(String msg){pendingAction="";setButtons(true);hideProgress();status.setVisibility(View.VISIBLE);status.setText(msg);updateWorkspaceCard();if(!readInterruptedMarker().isEmpty())handler.postDelayed(new Runnable(){public void run(){checkInterruptedWrite();}},500);}
    private void showRebootDialog(){
        new AlertDialog.Builder(this).setTitle("统一写入完成")
            .setMessage("整个 RCDB 工作区已写入设备。\n\n必须重启一次后所有修改才会生效。")
            .setCancelable(false)
            .setPositiveButton("立即重启",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){try{programming.reboot();}catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("重启失败，请手动重启："+shortError(t));}}}).show();
    }

    private void showProgress(String text,int current,int total){
        if(progressRow!=null)progressRow.setVisibility(View.VISIBLE);
        if(progressBar!=null){int percent=total>0?Math.max(0,Math.min(100,Math.round(current*100f/total))):0;progressBar.setIndeterminate(false);progressBar.setMax(100);progressBar.setProgress(percent);if(progressText!=null)progressText.setText(percent+"%");}
    }
    private void updateProgress(String text,int current,int total){
        if(progressBar==null||progressText==null)return;
        if(progressRow!=null)progressRow.setVisibility(View.VISIBLE);
        if(total<=0){progressBar.setIndeterminate(false);progressBar.setProgress(0);progressText.setText("0%");return;}
        int percent=Math.max(0,Math.min(100,Math.round(current*100f/total)));
        progressBar.setIndeterminate(false);progressBar.setMax(100);progressBar.setProgress(percent);progressText.setText(percent+"%");
    }
    private void startBackupProgress(File folder,String label){
        stopBackupProgress(); progressFolder=folder; progressLabel=label; expectedBackupFiles=getSharedPreferences("pdc760_writer",MODE_PRIVATE).getInt("expected_rcdb_files",96); if(expectedBackupFiles<1)expectedBackupFiles=96;
        updateProgress(label,0,expectedBackupFiles);
        backupProgressPoller=new Runnable(){public void run(){if(progressFolder==null||pendingAction.isEmpty())return;int count=countFiles(progressFolder);updateProgress(progressLabel,Math.min(count,expectedBackupFiles),expectedBackupFiles);if(!pendingAction.isEmpty())handler.postDelayed(this,250);}};
        handler.post(backupProgressPoller);
    }
    private void stopBackupProgress(){if(backupProgressPoller!=null)handler.removeCallbacks(backupProgressPoller);backupProgressPoller=null;progressFolder=null;}
    private int countFiles(File f){if(f==null||!f.exists())return 0;if(f.isFile())return 1;File[] fs=f.listFiles();if(fs==null)return 0;int n=0;for(File x:fs)n+=countFiles(x);return n;}
    private void hideProgress(){stopBackupProgress();if(progressRow!=null)progressRow.setVisibility(View.GONE);}
    private void hideProgressDelayed(){handler.postDelayed(new Runnable(){public void run(){hideProgress();}},600);}

    private void showAddZoneDialog(){
        if(!workspace.isLoaded()){status.setVisibility(View.VISIBLE);status.setText("请先完成设备读取。");return;}
        final EditText input=UiKit.input(this,"新区域名称","",false);input.setSelectAllOnFocus(true);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(UiKit.dp(this,16),UiKit.dp(this,8),UiKit.dp(this,16),0);box.addView(input);ScrollView scroll=new ScrollView(this);scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("新增区域").setView(scroll).setPositiveButton("创建",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){final String name=input.getText().toString().trim();new Thread(new Runnable(){public void run(){try{final int idx=workspace.addZone(name);runOnUiThread(new Runnable(){public void run(){selectedZone=idx;rebuildZones();updateWorkspaceCard();status.setVisibility(View.VISIBLE);status.setText("区域已创建到工作区");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setVisibility(View.VISIBLE);status.setText("新增区域失败："+shortError(e));}});}}},"add-zone").start();}}).setNegativeButton("取消",null).show();
    }
    private void showAreaManager(){
        if(!workspace.isLoaded()||selectedZone<0||selectedZone>=zones.size()){status.setVisibility(View.VISIBLE);status.setText("请先完成设备读取。");return;}
        String[] items={"新增信道加入当前区域","添加已有信道到当前区域","删除当前区域"};
        new AlertDialog.Builder(this).setTitle(workspace.zoneAlias(selectedZone)).setItems(items,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int which){if(which==0)showAddChannel();else if(which==1)addExistingChannels();else confirmDeleteZone(selectedZone);}}).setNegativeButton("关闭",null).show();
    }
    private void confirmDeleteZone(final int zoneIndex){
        if(zoneIndex<0||zoneIndex>=zones.size())return;
        if(zones.size()<=1){status.setVisibility(View.VISIBLE);status.setText("至少需要保留一个区域。");return;}
        final String alias=workspace.zoneAlias(zoneIndex);
        new AlertDialog.Builder(this).setTitle("删除区域")
            .setMessage("删除“"+alias+"”？\n\n区域中的信道不会被删除，仍保留在信道库中。相关预设和当前区域引用会自动修正，最终仍需统一写入设备。")
            .setPositiveButton("删除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){deleteZone(zoneIndex);}})
            .setNegativeButton("取消",null).show();
    }
    private void deleteZone(final int zoneIndex){
        new Thread(new Runnable(){public void run(){try{workspace.deleteZone(zoneIndex);runOnUiThread(new Runnable(){public void run(){try{int next=Math.min(zoneIndex,Math.max(0,workspace.zoneCount()-1));selectedZone=next;rebuildZones();updateWorkspaceCard();status.setVisibility(View.VISIBLE);status.setText("区域已删除，信道仍保留；尚未写入设备");}catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("刷新区域失败："+shortError(t));}}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setVisibility(View.VISIBLE);status.setText("删除区域失败："+shortError(e));}});}}},"delete-zone").start();
    }
    private void addExistingChannels(){
        try{RcdbFile d=workspace.digitalTable(),a=workspace.analogTable();List<RcdbChannel> all=new ArrayList<>();List<String> names=new ArrayList<>();for(int i=0;i<d.count();i++){all.add(RcdbChannel.fromTable(d,i,true));names.add("数字 | "+d.alias(i)+" ["+i+"]");}for(int i=0;i<a.count();i++){all.add(RcdbChannel.fromTable(a,i,false));names.add("模拟 | "+a.alias(i)+" ["+i+"]");}
            boolean[] checked=new boolean[all.size()];new AlertDialog.Builder(this).setTitle("选择要加入当前区域的信道").setMultiChoiceItems(names.toArray(new String[0]),checked,new DialogInterface.OnMultiChoiceClickListener(){public void onClick(DialogInterface dialog,int which,boolean isChecked){checked[which]=isChecked;}}).setPositiveButton("加入区域",new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,int w){final List<int[]> chosen=new ArrayList<>();int di=0,ai=0;for(int i=0;i<checked.length;i++){if(checked[i])chosen.add(new int[]{i<d.count()?0:1,i<d.count()?i:i-d.count()});}new Thread(new Runnable(){public void run(){try{for(int[] c:chosen)workspace.addExistingChannelToZone(selectedZone,c[0],c[1]);runOnUiThread(new Runnable(){public void run(){loadChannels(selectedZone);updateWorkspaceCard();status.setVisibility(View.VISIBLE);status.setText("信道已加入当前区域");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setVisibility(View.VISIBLE);status.setText("加入区域失败："+shortError(e));}});}}},"zone-add-existing").start();}}).setNegativeButton("取消",null).show();
        }catch(Throwable e){status.setVisibility(View.VISIBLE);status.setText("读取信道失败："+shortError(e));}
    }

    private void showAddChannel(){
        if(!workspace.isLoaded()){status.setVisibility(View.VISIBLE);status.setText("请先完成设备读取。");return;}
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(UiKit.dp(this,16),UiKit.dp(this,8),UiKit.dp(this,16),0);
        EditText name=UiKit.input(this,"信道名称","新建信道",false);name.setSelectAllOnFocus(true);form.addView(name);
        EditText rx=UiKit.input(this,"RX 接收频率 MHz","",false);rx.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);form.addView(rx);
        EditText tx=UiKit.input(this,"TX 发射频率 MHz","",false);tx.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);form.addView(tx);
        Spinner type=new Spinner(this);ArrayAdapter<String> ta=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"数字信道","模拟信道"});ta.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);type.setAdapter(ta);form.addView(type);
        Spinner zone=new Spinner(this);List<String> zn=new ArrayList<>();for(int i=0;i<zones.size();i++)zn.add(workspace.zoneAlias(i));ArrayAdapter<String> za=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,zn);za.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);zone.setAdapter(za);zone.setSelection(Math.max(0,selectedZone));form.addView(zone);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        new AlertDialog.Builder(this).setTitle("新增信道").setView(scroll).setPositiveButton("创建并编辑",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){createChannel(name.getText().toString(),rx.getText().toString(),tx.getText().toString(),type.getSelectedItemPosition(),zone.getSelectedItemPosition());}}).setNegativeButton("取消",null).show();
    }
    private void createChannel(final String name,final String rx,final String tx,final int type,final int zoneIndex){
        new Thread(new Runnable(){public void run(){try{long rxh=Dsp.mhz2hz(rx),txh=Dsp.mhz2hz(tx);if(name.trim().isEmpty())throw new Exception("信道名称不能为空");if(rxh<=0||txh<=0)throw new Exception("频率格式错误");final int idx=workspace.addChannel(type,zoneIndex,name.trim(),rxh,txh);runOnUiThread(new Runnable(){public void run(){selectedZone=zoneIndex;rebuildZones();loadChannels(zoneIndex);for(ChannelRow row:channels)if(row.channelType==type&&row.channelIndex==idx){openChannel(row);break;}}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setVisibility(View.VISIBLE);status.setText("新增失败："+shortError(e));}});}}},"add-channel").start();
    }
    private void confirmDeleteChannel(final ChannelRow row){new AlertDialog.Builder(this).setTitle("删除信道").setMessage(row.alias+"\n\n将从所有区域删除该信道，并同步修正相关引用。最终仍需统一写入设备。").setPositiveButton("删除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){deleteChannel(row);}}).setNegativeButton("取消",null).show();}
    private void deleteChannel(final ChannelRow row){new Thread(new Runnable(){public void run(){try{workspace.deleteChannel(row.channelType,row.channelIndex);runOnUiThread(new Runnable(){public void run(){rebuildZones();loadChannels(selectedZone);status.setVisibility(View.VISIBLE);status.setText("信道已从工作区删除，尚未写入设备");}});}catch(final Throwable e){runOnUiThread(new Runnable(){public void run(){status.setVisibility(View.VISIBLE);status.setText("删除失败："+shortError(e));}});}}},"delete-channel").start();}

    private void showBackupManager(){
        List<RcdbBackupManager.Entry> entries=RcdbBackupManager.list(this);
        if(entries.isEmpty()){status.setVisibility(View.VISIBLE);status.setText("还没有可恢复的 RCDB 备份。首次读取设备后会自动保留原始备份。");return;}
        final String[] labels=new String[entries.size()];
        for(int i=0;i<entries.size();i++)labels[i]=entries.get(i).label();
        new AlertDialog.Builder(this).setTitle("RCDB 备份与恢复")
            .setItems(labels,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int which){confirmRestore(entries.get(which).folder);}})
            .setNegativeButton("关闭",null).show();
    }

    private void confirmRestore(final File backupFolder){
        new AlertDialog.Builder(this).setTitle("恢复 RCDB 备份")
            .setMessage("将从以下备份恢复整机 RCDB：\n\n"+backupFolder.getName()+"\n\n恢复前会先备份设备当前配置，写入完成后必须重启。")
            .setPositiveButton("恢复",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){startRestore(backupFolder);}})
            .setNegativeButton("取消",null).show();
    }

    private void startRestore(File backupFolder){
        if(!connected){status.setVisibility(View.VISIBLE);status.setText("系统写频服务尚未连接，请稍后再试。");return;}
        if(!pendingAction.isEmpty())return;
        if(backupFolder==null||!new File(backupFolder,"DMR/DMR_C_DChannel").isFile()){status.setVisibility(View.VISIBLE);status.setText("所选备份不完整");return;}
        restoreFolder=backupFolder;
        File base=RcdbBackupManager.baseDir(this); String stamp=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());
        prewriteBackup=new File(base,"prewrite-restore-"+stamp).getAbsolutePath();
        File dir=new File(prewriteBackup);if(!dir.mkdirs()&&!dir.isDirectory()){status.setVisibility(View.VISIBLE);status.setText("无法创建恢复前备份目录");return;}
        pendingAction="restore-backup";setButtons(false);status.setVisibility(View.VISIBLE);status.setText("正在备份设备当前配置，准备恢复…");startBackupProgress(new File(prewriteBackup,"DMR"),"恢复前备份");
        CodeplugClient.startExternalBackup(this,prewriteBackup);
        handler.postDelayed(new Runnable(){public void run(){if("restore-backup".equals(pendingAction))failWrite("恢复前备份超时");}},90000);
    }

    private void programRestoreBackup(){
        if(restoreFolder==null||!new File(restoreFolder,"DMR/DMR_C_DChannel").isFile()){failWrite("恢复备份不完整");return;}
        RcdbBackupManager.trim(this); writeInterruptedMarker(prewriteBackup);
        stopBackupProgress();pendingAction="restore-write";status.setVisibility(View.VISIBLE);status.setText("正在恢复 RCDB 备份，请勿操作设备…");showProgress("正在恢复 RCDB…",0,1);
        try{programming.programFolder(new File(restoreFolder,"DMR").getAbsolutePath());}
        catch(Throwable t){failWrite("启动恢复失败："+shortError(t));return;}
        handler.postDelayed(new Runnable(){public void run(){if("restore-write".equals(pendingAction))failWrite("恢复写入超时");}},180000);
    }

    private File interruptedMarker(){return new File(getFilesDir(),"rcdb-write-interrupted.txt");}
    private void writeInterruptedMarker(String backupPath){try{File f=interruptedMarker();FileOutputStream out=new FileOutputStream(f);out.write((backupPath==null?"":backupPath).getBytes("UTF-8"));out.close();}catch(Throwable ignored){}}
    private String readInterruptedMarker(){try{File f=interruptedMarker();if(!f.isFile())return "";FileInputStream in=new FileInputStream(f);byte[] b=new byte[(int)f.length()];int n=in.read(b);in.close();return new String(b,0,Math.max(0,n),"UTF-8").trim();}catch(Throwable t){return "";}}
    private void clearInterruptedMarker(){try{interruptedMarker().delete();}catch(Throwable ignored){} interruptedBackup="";}

    private void checkInterruptedWrite(){
        final String backup=readInterruptedMarker();
        if(backup.isEmpty())return;
        File f=new File(backup);
        if(!new File(f,"DMR/DMR_C_DChannel").isFile()){clearInterruptedMarker();return;}
        interruptedBackup=backup;
        new AlertDialog.Builder(this).setTitle("检测到上次写入未完成")
            .setMessage("软件上次可能在写入 RCDB 过程中退出。\n\n写入前备份仍然保留：\n"+backup+"\n\n建议立即恢复该备份，避免设备配置处于不完整状态。")
            .setCancelable(false)
            .setPositiveButton("恢复备份",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(connected)startRestore(new File(interruptedBackup));else status.setVisibility(View.VISIBLE);status.setText("写频服务连接中，请稍后再从“RCDB 备份与恢复”执行。");}})
            .setNegativeButton("保留当前配置",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){clearInterruptedMarker();status.setVisibility(View.VISIBLE);status.setText("已保留设备当前配置；原始备份仍可在备份管理中恢复。");}}).show();
    }

    @Override public void onConnected(){connected=true;runOnUiThread(new Runnable(){public void run(){if(pendingAction.isEmpty()&&status!=null)status.setVisibility(View.GONE);}});}
    @Override public void onError(final String message){connected=false;runOnUiThread(new Runnable(){public void run(){if("read".equals(pendingAction))failRead(message);else if(!pendingAction.isEmpty())failWrite(message);}});}
    @Override public void onCallback(final int type,final String message,final int total,final int current){
        runOnUiThread(new Runnable(){public void run(){
            if(type==2&&"read".equals(pendingAction)){stopBackupProgress();finishRead(message);return;}
            if(type==3&&"read".equals(pendingAction)){failRead("读取设备 RCDB 失败");return;}
            if(type==2&&"restore-backup".equals(pendingAction)){stopBackupProgress();programRestoreBackup();return;}
            if(type==2&&"backup".equals(pendingAction)){stopBackupProgress();programWorkspace();return;}
            if(type==3&&"backup".equals(pendingAction)){failWrite("写入前备份失败");return;}
            if(type==3&&"restore-backup".equals(pendingAction)){failWrite("恢复前的当前配置备份失败");return;}
            if(total>0&&current>=0){String action="read".equals(pendingAction)?"读取 RCDB":("backup".equals(pendingAction)||"restore-backup".equals(pendingAction))?"写入前备份":"写入 RCDB";updateProgress(action,current,total);status.setVisibility(View.VISIBLE);status.setText(action+" "+current+"/"+total);}
            if(type==48||type==45||type==49||type==8||type==21){status.setVisibility(View.VISIBLE);status.setText("正在写入 RCDB "+(current>0&&total>0?current+"/"+total:"…"));}
            else if(type==50||type==44){
                if("write".equals(pendingAction)){
                    try{RcdbBackupManager.archiveWorkspace(MainActivity.this,workspace.dmrDir(),"write-");}catch(Throwable ignored){}
                    clearInterruptedMarker(); pendingAction="";workspace.markClean();setButtons(true);updateWorkspaceCard();updateProgress("RCDB 写入完成",1,1);hideProgressDelayed();status.setVisibility(View.VISIBLE);status.setText("全部 RCDB 写入完成，请重启设备。");showRebootDialog();
                }else if("restore-write".equals(pendingAction)){
                    clearInterruptedMarker(); pendingAction="";setButtons(true);updateProgress("RCDB 恢复完成",1,1);hideProgressDelayed();status.setVisibility(View.VISIBLE);status.setText("RCDB 备份恢复完成，请重启设备。");
                    new AlertDialog.Builder(MainActivity.this).setTitle("恢复完成").setMessage("备份已写入设备，必须重启后生效。").setCancelable(false)
                        .setPositiveButton("立即重启",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){try{programming.reboot();}catch(Throwable t){status.setVisibility(View.VISIBLE);status.setText("重启失败，请手动重启："+shortError(t));}}}).show();
                }
            }
            else if(type==47||type==51||type==52||type==7||type==12||type==25)failWrite("写频失败，类型 "+type);
        }});
    }

    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==REQ_EDIT){loadChannels(selectedZone);return;}
        if(req==REQ_MORE&&res==RESULT_OK){
            if(data!=null&&data.getBooleanExtra(MoreActivity.EXTRA_OPEN_BACKUP,false))showBackupManager();
            else{updateWorkspaceCard();loadChannels(selectedZone);}
        }
    }
    @Override protected void onResume(){super.onResume();if(updater!=null)updater.resumePendingInstall();if(workspace!=null&&workspace.isLoaded()&&!loading&&pendingAction.isEmpty()){updateWorkspaceCard();loadChannels(selectedZone);}}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(programming!=null)programming.close();super.onDestroy();}

    private final class ChannelAdapter extends BaseAdapter{
        public int getCount(){return channels.size();}
        public Object getItem(int p){return channels.get(p);}
        public long getItemId(int p){return p;}
        public View getView(int position,View convertView,ViewGroup parent){
            ChannelRow r=channels.get(position); int rowBg=r.dirty?0xfffff7d6:(position%2==0?Color.WHITE:UiKit.ROW_ALT);
            LinearLayout card=new LinearLayout(MainActivity.this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(UiKit.dp(MainActivity.this,7),UiKit.dp(MainActivity.this,3),UiKit.dp(MainActivity.this,5),UiKit.dp(MainActivity.this,3));
            card.setMinimumHeight(UiKit.dp(MainActivity.this,56)); card.setBackgroundColor(rowBg);
            TextView alias=UiKit.text(MainActivity.this,(r.dirty?"● ":(r.channelType==1?"◇ ":"◆ "))+r.alias,11.8f,UiKit.PRIMARY); alias.setTypeface(Typeface.DEFAULT_BOLD); alias.setMaxLines(2); alias.setEllipsize(TextUtils.TruncateAt.END); card.addView(alias);
            LinearLayout row=UiKit.row(MainActivity.this);
            row.addView(frequencyCell("RX  "+fmtHz(r.rx)),new LinearLayout.LayoutParams(0,UiKit.dp(MainActivity.this,23),1.05f));
            row.addView(frequencyCell("TX  "+fmtHz(r.tx)),new LinearLayout.LayoutParams(0,UiKit.dp(MainActivity.this,23),1.05f));
            TextView mode=UiKit.text(MainActivity.this,r.channelType==1?"模拟":"数字",10,r.channelType==1?UiKit.WARN:UiKit.ACCENT); mode.setTypeface(Typeface.DEFAULT_BOLD); mode.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(mode,new LinearLayout.LayoutParams(0,UiKit.dp(MainActivity.this,23),0.62f)); card.addView(row); return card;
        }
        private TextView frequencyCell(String text){TextView v=UiKit.text(MainActivity.this,text,10.2f,UiKit.TEXT);v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);return v;}
    }

    private void showVersionDialog(){
        String version="?";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Throwable ignored){}
        String text="ARCH-海能达助手\n版本："+version+"\n\n"
            +"此软件根据BH4RPN的PDC680写频助手更改生成。\n作者：BG2GA\n\n"
            +"工作流程\n手动读取完整 RCDB → 在工作区连续编辑多个信道 → 统一写入一次 → 重启一次。\n\n"
            +"免责声明\n本软件仅用于个人无线电设备配置、学习与维护。所有频率、功率、信道和接收组参数的修改由使用者自行确认并承担风险。请严格遵守所在国家或地区的无线电管理法规。\n\n"
            +"ARCH 项目主页\nhttps://arch.hljrsa.cn";
        TextView view=new TextView(this); view.setText(text); view.setTextSize(13); view.setTextColor(UiKit.TEXT); view.setLinkTextColor(UiKit.ACCENT); view.setAutoLinkMask(Linkify.WEB_URLS); view.setMovementMethod(LinkMovementMethod.getInstance());
        view.setPadding(UiKit.dp(this,18),UiKit.dp(this,12),UiKit.dp(this,18),UiKit.dp(this,8));
        ScrollView scroll=new ScrollView(this); scroll.addView(view);
        new AlertDialog.Builder(this).setTitle("版本说明").setView(scroll)
            .setNeutralButton("检查更新",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(updater==null)updater=new Updater(MainActivity.this);updater.check(false,null);}})
            .setPositiveButton("关闭",null).show();
    }

    static String fmtHz(long hz){if(hz<=0)return "—";return String.format(Locale.US,"%.6f",hz/1000000.0d);}
    static String powerName(int v){if(v==0)return "低";if(v==1)return "中";if(v==2)return "高";return String.valueOf(v);}
    static String toneName(int type,int value){return RcdbFile.toneName(type,value);}
    static String toneLine(Object p){return "";}
    static String shortError(Throwable t){if(t==null)return "未知错误";String m=t.getMessage();if(m==null||m.isEmpty())m=t.getClass().getSimpleName();m=ChineseText.clean(m);return m.length()>180?m.substring(0,180):m;}
}

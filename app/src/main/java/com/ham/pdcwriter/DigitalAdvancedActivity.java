package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;

/** 中文数字信道完整参数编辑器。 */
public class DigitalAdvancedActivity extends SwipeBackActivity implements CodeplugClient.Listener {
    private int chIndex, zoneId, position;
    private String alias = "";
    private RcdbChannel original;
    private int beanIndex = -1;
    private TextView status;
    private LinearLayout form;
    private TableLayout currentTable;
    private final Map<String, Ctrl> controls = new LinkedHashMap<>();
    private final List<String> present = new ArrayList<>();
    private List<String[]> contacts = new ArrayList<>();
    private List<Object> rxGroups = new ArrayList<>();
    private List<Object> scans = new ArrayList<>();
    private List<Object> roams = new ArrayList<>();
    private List<Object> priorScans = new ArrayList<>();
    private List<Object> emergencies = new ArrayList<>();
    private List<Object> zoneChannels = new ArrayList<>();
    private CodeplugClient writeClient;
    private boolean connected;
    private String writeStage = "";
    private String writeFolder = "";
    private android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());

    private static final class Pick {
        final int value; final String label;
        Pick(int value,String label){this.value=value;this.label=label;}
    }
    private interface Ctrl { int value() throws Exception; String text(); }
    private static class TextCtrl implements Ctrl {
        final EditText e; final int def;
        TextCtrl(EditText e,int def){this.e=e;this.def=def;}
        public int value(){try{return Integer.parseInt(e.getText().toString().trim());}catch(Throwable t){return def;}}
        public String text(){return e.getText().toString();}
    }
    private static class SwitchCtrl implements Ctrl {
        final Switch s;
        SwitchCtrl(Switch s){this.s=s;}
        public int value(){return s.isChecked()?1:0;}
        public String text(){return s.isChecked()?"开启":"关闭";}
    }
    private static class ChoiceCtrl implements Ctrl {
        final Spinner s; final List<Pick> picks;
        ChoiceCtrl(Spinner s,List<Pick> picks){this.s=s;this.picks=picks;}
        public int value(){int p=s.getSelectedItemPosition();return p>=0&&p<picks.size()?picks.get(p).value:0;}
        public String text(){return String.valueOf(s.getSelectedItem());}
    }
    private static class ScanCtrl implements Ctrl {
        final Spinner s; final List<int[]> meta; final List<String> labels;
        ScanCtrl(Spinner s,List<String> labels,List<int[]> meta){this.s=s;this.labels=labels;this.meta=meta;}
        public int value(){int p=s.getSelectedItemPosition();return p>=0&&p<meta.size()?meta.get(p)[1]:0;}
        public int use(){int p=s.getSelectedItemPosition();return p>=0&&p<meta.size()?meta.get(p)[0]:0;}
        public String text(){return String.valueOf(s.getSelectedItem());}
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chIndex=getIntent().getIntExtra("chIndex",-1);
        zoneId=getIntent().getIntExtra("zoneId",0);
        position=getIntent().getIntExtra("position",0);
        alias=safe(getIntent().getStringExtra("alias"));
        String last=getSharedPreferences("pdc760_writer",MODE_PRIVATE).getString("last_full_backup","");
        if(last!=null&&last.length()>0){ java.io.File d=new java.io.File(last,"DMR"); if(d.isDirectory()) RcdbNameStore.setFallbackDir(d.getAbsolutePath()); }
        buildShell();
        load();
    }

    private void buildShell() {
        LinearLayout root=UiKit.root(this);
        root.setPadding(UiKit.dp(this,10),UiKit.dp(this,8),UiKit.dp(this,10),UiKit.dp(this,7));
        TextView title=UiKit.text(this,"数字信道完整参数",21,UiKit.PRIMARY_DARK);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); root.addView(title);
        root.addView(UiKit.text(this,"信道 "+alias+" · 全部选项使用中文名称",11,UiKit.MUTED));
        ScrollView scroll=new ScrollView(this); form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL); form.setPadding(0,UiKit.dp(this,5),0,UiKit.dp(this,8)); scroll.addView(form);
        root.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        status=UiKit.status(this); root.addView(status);
        Button save=UiKit.button(this,"保存到工作区（暂不写设备）",UiKit.OK);
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View v){confirmSave();}}); root.addView(save);
        setContentView(root);
    }

    private void load() {
        status.setText("正在读取设备 RCDB 数字信道原文…");
        new Thread(new Runnable(){public void run(){
            try{
                final RcdbWorkspace ws=RcdbWorkspace.get(DigitalAdvancedActivity.this);
                final RcdbChannel bean=RcdbChannel.fromTable(ws.digitalTable(),chIndex,true);
                try{RcdbFile ct=ws.contactsTable();contacts.clear();for(int i=0;i<ct.count();i++)contacts.add(new String[]{String.valueOf(ct.getInt(i,32)),ct.alias(i),String.valueOf(ct.getInt(i,36))});}catch(Throwable ignored){}
                RcdbNameStore.setPrimaryDir(ws.dmrDir().getAbsolutePath());
                for(String n:RcdbNameStore.scanNames()) scans.add(Dsp.Named.scan(n));
                for(String n:RcdbNameStore.roamNames()) roams.add(Dsp.Named.roam(n));
                for(String n:RcdbNameStore.priorScanNames()) priorScans.add(Dsp.Named.prior(n));
                for(String n:RcdbNameStore.emergencyNames()) emergencies.add(Dsp.Named.emergency(n));
                beanIndex=chIndex;
                runOnUiThread(new Runnable(){public void run(){original=bean;render(bean);updateLoadedStatus();}});
            }catch(final Throwable t){runOnUiThread(new Runnable(){public void run(){status.setText("RCDB 读取失败："+MainActivity.shortError(t));}});}
        }},"pdc760-digital-load").start();
    }

    private void updateLoadedStatus(){status.setText("已从 RCDB 工作区加载：数字信道表第 "+(chIndex+1)+" 条，记录索引 "+chIndex+"。");}
    private void render(RcdbChannel b) {
        form.removeAllViews(); controls.clear(); present.clear();
        section("基本参数");
        addText("ChannelAlias","信道名称","",b.getString("ChannelAlias"),false);
        addChoice("PowerLevel","发射功率",names("低功率","中功率","高功率"),vals(0,1,2),b.getInt("PowerLevel"));
        addSwitch("TalkAround","Talkaround（脱网直通）",b.getInt("TalkAround"));
        addSwitch("VOX","VOX 声控发射",b.getInt("VOX"));
        addSwitch("SpecialFrame","特殊帧",b.getInt("SpecialFrame"));
        addChoice("PTrunkingDesignedTXSlot","伪集群指定发射时隙",names("时隙 1","时隙 2"),vals(0,1),b.getInt("PTrunkingDesignedTXSlot"));
        addSwitch("QuickGPS","快速 GPS",b.getInt("QuickGPS"));
        addFreq("RXFrequency","接收频率（MHz）",b.getLong("RXFrequency"));
        addFreq("TXFrequency","发射频率（MHz）",b.getLong("TXFrequency"));

        section("呼叫与超时");
        addChoice("TXAdmit","发射允许",names("始终允许","信道空闲","色码不匹配"),vals(0,1,2),b.getInt("TXAdmit"));
        addText("TXTimeoutTime","发射超时时间（5秒步进）","例如 180",String.valueOf(b.txTimeoutSeconds()),false);
        addText("TOTPrealertTime","TOT 预警时间（秒）","例如 10",String.valueOf(b.getInt("TOTPrealertTime")),false);
        addText("TOTRekeyTime","TOT 重锁时间（秒）","例如 5",String.valueOf(b.getInt("TOTRekeyTime")),false);
        addText("TOTResetTime","TOT 重置时间（秒）","例如 5",String.valueOf(b.getInt("TOTResetTime")),false);
        addChoice("ColorCode","色码",rangeLabels("色码 ",1,15),rangeValues(1,15),b.getInt("ColorCode"));
        addSwitch("PrivateCallConfirmed","个呼确认",b.getInt("PrivateCallConfirmed"));
        addSwitch("EnhancedChannelAccess","增强信道接入",b.getInt("EnhancedChannelAccess"));
        addSwitch("ReliablePriorityInterruptTransmit","可靠优先中断发送",b.getInt("ReliablePriorityInterruptTransmit"));
        addSwitch("EmergencyAlarmAck","紧急报警确认",b.getInt("EmergencyAlarmAck"));
        addReference("RXGroupList","接收组列表",rxGroupPicks(),b.getInt("RXGroupList"));
        addReference("TXContactsID","发射联系人",contactPicks(),b.getInt("TXContactsID"));
        addChoice("CallType","呼叫类型",names("个呼","组呼","全呼"),vals(0,1,2),b.getInt("CallType"));

        section("扫描与时隙");
        addScanList(b);
        addSwitch("AutoStartScanRoam","自动开始扫描 / 漫游",b.getInt("AutoStartScanRoam"));
        addChoice("SlotOperation","时隙",names("时隙 1","时隙 2","伪集群"),vals(0,1,2),b.getInt("SlotOperation"));
        addSwitch("PriorDigitalCHScan","优先数字信道扫描",b.getInt("PriorDigitalCHScan"));
        addReference("PriorDigitalCHScanList","优先数字扫描列表",priorScanPicks(),b.getInt("PriorDigitalCHScanList"));

        section("加密");
        addSwitch("Encrypt","启用加密",b.getInt("Encrypt"));
        addChoice("EncryptType","加密类型",names("基本加密","增强加密"),vals(0,1),b.getInt("EncryptType"));
        addSwitch("RandomKeyEncrypt","随机密钥加密",b.getInt("RandomKeyEncrypt"));
        addSwitch("MultiKeyDecrypt","多密钥解密",b.getInt("MultiKeyDecrypt"));
        addSwitch("RXOnly","仅接收",b.getInt("RXOnly"));
        addText("EncryptKey","加密密钥编号","0-255",String.valueOf(b.getInt("EncryptKey")),false);
        addText("OvertheAirEncryptKeyNumber","空中加密密钥编号","0-255",String.valueOf(b.getInt("OvertheAirEncryptKeyNumber")),false);
        addChoice("OvertheAirEncryptType","空中加密类型",names("类型 0（默认）","类型 1","类型 2","类型 3"),vals(0,1,2,3),b.getInt("OvertheAirEncryptType"));
        addSwitch("OnlyReceiveEncryptAir","仅接收加密空中信号",b.getInt("OnlyReceiveEncryptAir"));
        addSwitch("PriorityInterruptEncode","优先中断编码",b.getInt("PriorityInterruptEncode"));
        addSwitch("PriorityInterruptDecode","优先中断解码",b.getInt("PriorityInterruptDecode"));

        section("其他");
        addChoice("InCallTXAdmit","通话中发射允许",names("始终允许","跟随发射允许","色码空闲","优先中断"),vals(0,1,2,3),b.getInt("InCallTXAdmit"));
        addReference("EmergencySystem","紧急系统",emergencyPicks(),b.getInt("EmergencySystem"));
        addChoice("TimingLeaderPreference","定时主导偏好",names("系统默认（0）","选项 1","选项 2","选项 3"),vals(0,1,2,3),b.getInt("TimingLeaderPreference"));
        addReference("PhoneSystem","电话系统",phonePicks(),b.getInt("PhoneSystem"));
        addReference("RRSChannel","RRS 回退信道",channelPicks(),b.getInt("RRSChannel"));
        addReference("LocationInfoRevertChannel","位置信息回退信道",channelPicks(),b.getInt("LocationInfoRevertChannel"));
    }

    private void section(String title){
        form.addView(UiKit.sectionLabel(this,title));
        currentTable=UiKit.table(this); currentTable.addView(UiKit.tableHeader(this,"参数","设置"));
        form.addView(currentTable,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addText(String name,String label,String hint,String current,boolean readOnly){
        EditText e=UiKit.input(this,hint,current,true); e.setInputType("ChannelAlias".equals(name)?InputType.TYPE_CLASS_TEXT:(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL));
        if(readOnly)e.setEnabled(false); controls.put(name,new TextCtrl(e,parseInt(current,0))); present.add(name);
        UiKit.addTableRow(this,currentTable,label,e,present.size()%2==0);
    }
    private void addFreq(String name,String label,long hz){
        String text=hz<=0?"":String.format(Locale.US,"%.6f",hz/1000000.0d);
        EditText e=UiKit.input(this,"例如 438.500000",text,false); e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setEnabled(true);e.setFocusable(true);e.setFocusableInTouchMode(true);e.setClickable(true);e.setSelectAllOnFocus(true);
        controls.put(name,new TextCtrl(e,(int)Math.max(0,Math.min(Integer.MAX_VALUE,hz)))); present.add(name);
        UiKit.addTableRow(this,currentTable,label,e,present.size()%2==0);
    }
    private void addSwitch(String name,String label,int value){
        Switch sw=new Switch(this); sw.setChecked(value!=0);
        controls.put(name,new SwitchCtrl(sw)); present.add(name); UiKit.addTableRow(this,currentTable,label,sw,present.size()%2==0);
    }
    private void addChoice(String name,String label,String[] labels,int[] values,int current){
        List<Pick> picks=new ArrayList<>(); for(int i=0;i<labels.length;i++)picks.add(new Pick(values[i],labels[i]));
        ensurePick(picks,current,"保留当前值");
        Spinner s=spinner(picks); selectPick(s,picks,current); controls.put(name,new ChoiceCtrl(s,picks)); present.add(name);
        UiKit.addTableRow(this,currentTable,label,s,present.size()%2==0);
    }
    private void addReference(String name,String label,List<Pick> picks,int current){
        ensurePick(picks,current,"保留当前值"); Spinner s=spinner(picks); selectPick(s,picks,current);
        controls.put(name,new ChoiceCtrl(s,picks)); present.add(name); UiKit.addTableRow(this,currentTable,label,s,present.size()%2==0);
    }
    private void addReadOnly(String label,String value){
        TextView v=UiKit.text(this,value,11,UiKit.MUTED); UiKit.addTableRow(this,currentTable,label,v,present.size()%2==0);
    }

    private void addScanList(RcdbChannel b){
        int use=b.getInt("UseScanListRoamList"), idx=b.getInt("ScanListRoamList");
        List<String> labels=new ArrayList<>(); List<int[]> meta=new ArrayList<>();
        labels.add("不使用"); meta.add(new int[]{0,0});
        for(int i=0;i<scans.size();i++){labels.add("扫描列表："+Dsp.gs(scans.get(i),"ScanListAlias"));meta.add(new int[]{1,i+1});}
        for(int i=0;i<roams.size();i++){labels.add("漫游列表："+Dsp.gs(roams.get(i),"RoamListAlias"));meta.add(new int[]{2,i+1});}
        int selected=0; for(int i=0;i<meta.size();i++)if(meta.get(i)[0]==use&&meta.get(i)[1]==idx){selected=i;break;}
        if(selected==0&&(use!=0||idx!=0)){labels.add("保留当前值："+(use==1?"扫描列表":use==2?"漫游列表":"类型 "+use)+" "+idx);meta.add(new int[]{use,idx});selected=labels.size()-1;}
        Spinner s=new Spinner(this); adapter(s,labels); s.setSelection(selected);
        ScanCtrl c=new ScanCtrl(s,labels,meta); controls.put("ScanListRoamList",c); present.add("ScanListRoamList");
        UiKit.addTableRow(this,currentTable,"扫描 / 漫游列表",s,present.size()%2==0);
    }

    private List<Pick> rxGroupPicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(0,"不使用接收组"));for(int i=0;i<rxGroups.size();i++)p.add(new Pick(i+1,Dsp.gs(rxGroups.get(i),"rxGroupName")+"（第 "+(i+1)+" 组）"));return p;}
    private List<Pick> contactPicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(0,"不使用联系人"));for(String[] c:contacts)p.add(new Pick(parseInt(c[0],0),c[1]+" · "+c[0]+(parseInt(c[2],0)==1?"（组呼）":"（个呼）")));return p;}
    private List<Pick> priorScanPicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(0,"不使用优先扫描列表"));for(int i=0;i<priorScans.size();i++)p.add(new Pick(i+1,Dsp.gs(priorScans.get(i),"ScanListAlias")+"（第 "+(i+1)+" 个）"));return p;}
    private List<Pick> emergencyPicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(0,"不使用紧急系统"));for(int i=0;i<emergencies.size();i++)p.add(new Pick(i+1,Dsp.gs(emergencies.get(i),"EmergencySystemAlias")+"（第 "+(i+1)+" 个）"));return p;}
    private List<Pick> phonePicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(0,"不使用电话系统"));for(int i=1;i<=32;i++)p.add(new Pick(i,"电话系统 "+i+"（设备编号 "+i+"）"));return p;}
    private List<Pick> channelPicks(){List<Pick> p=new ArrayList<>();p.add(new Pick(65535,"禁用回退信道"));try{RcdbFile d=RcdbWorkspace.get(this).digitalTable();for(int i=0;i<d.count();i++)p.add(new Pick(i+1,d.alias(i)+"（第 "+(i+1)+" 个数字信道）"));}catch(Throwable ignored){}return p;}

    private Spinner spinner(List<Pick> picks){Spinner s=new Spinner(this);List<String> labels=new ArrayList<>();for(Pick p:picks)labels.add(p.label);adapter(s,labels);return s;}
    private void adapter(Spinner s,List<String> labels){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
    private static void ensurePick(List<Pick> picks,int value,String prefix){for(Pick p:picks)if(p.value==value)return;picks.add(new Pick(value,prefix+"（"+value+"）"));}
    private static void selectPick(Spinner s,List<Pick> picks,int value){for(int i=0;i<picks.size();i++)if(picks.get(i).value==value){s.setSelection(i);return;}}
    private static String[] names(String...v){return v;} private static int[] vals(int...v){return v;}
    private static String[] rangeLabels(String prefix,int lo,int hi){String[]a=new String[hi-lo+1];for(int i=lo;i<=hi;i++)a[i-lo]=prefix+i;return a;}
    private static int[] rangeValues(int lo,int hi){int[]a=new int[hi-lo+1];for(int i=lo;i<=hi;i++)a[i-lo]=i;return a;}

    private void confirmSave(){
        new AlertDialog.Builder(this).setTitle("保存到 RCDB 工作区")
            .setMessage("只修改本机工作区中的当前数字信道，不会立即写设备，也不会重启。\n\n全部信道编辑完成后，回到主界面统一写入。")
            .setPositiveButton("保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int which){saveWorkspace();}})
            .setNegativeButton("取消",null).show();
    }

    private void saveWorkspace(){
        status.setText("正在保存到 RCDB 工作区…");
        new Thread(new Runnable(){public void run(){
            try{
                RcdbWorkspace ws=RcdbWorkspace.get(DigitalAdvancedActivity.this);
                RcdbFile table=ws.digitalTable();
                applyValues(table,chIndex);
                ws.saveDigitalChannel(chIndex);
                runOnUiThread(new Runnable(){public void run(){
                    android.widget.Toast.makeText(DigitalAdvancedActivity.this,"已保存到工作区，尚未写入设备",android.widget.Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);finish();
                }});
            }catch(final Throwable t){runOnUiThread(new Runnable(){public void run(){status.setText("保存到工作区失败："+MainActivity.shortError(t));}});}
        }},"pdc760-digital-workspace").start();
    }

    private void prepareWrite(final String backupRoot){
        writeStage="prepare";
        status.setText("正在生成 RCDB 写频数据…");
        new Thread(new Runnable(){public void run(){
            try{
                java.io.File source=new java.io.File(backupRoot,"DMR");
                if(!source.isDirectory())throw new Exception("完整备份缺少 DMR 目录");
                java.io.File ext=getExternalFilesDir(null);
                java.io.File base=new java.io.File(ext!=null?ext:getFilesDir(),"ARCH_PDC760_WRITER");
                writeFolder=new java.io.File(base,"write/digital-"+stamp()).getAbsolutePath();
                RcdbFile.copyTree(source,new java.io.File(writeFolder));
                java.io.File tableFile=new java.io.File(writeFolder,"DMR_C_DChannel");
                RcdbFile table=RcdbFile.read(tableFile,RcdbChannel.DIGITAL_RECORD);
                if(chIndex<0||chIndex>=table.count())throw new Exception("RCDB 数字信道索引越界: "+chIndex);
                String got=table.alias(chIndex);
                if(original!=null&&!original.getString("ChannelAlias").equals(got))throw new Exception("RCDB 记录校验失败："+got);
                applyValues(table,chIndex);
                table.write(tableFile);
                runOnUiThread(new Runnable(){public void run(){
                    writeStage="write"; status.setText("正在进入写频模式并写入，请勿操作设备…");
                    try{writeClient.programFolder(writeFolder);}catch(Throwable t){failWrite("启动写频失败："+MainActivity.shortError(t));}
                }});
            }catch(final Throwable t){runOnUiThread(new Runnable(){public void run(){failWrite("生成写频数据失败："+MainActivity.shortError(t));}});}
        }},"pdc760-digital-prepare").start();
        handler.postDelayed(new Runnable(){public void run(){if("prepare".equals(writeStage)||"write".equals(writeStage))failWrite("写频操作超时");}},180000);
    }

    private void applyValues(RcdbFile table,int i) throws Exception {
        for(String name:present){
            Ctrl c=controls.get(name);
            if("ChannelAlias".equals(name)){table.setAlias(i,ChineseText.toDevice(c.text()));continue;}
            if("RXFrequency".equals(name)){long hz=Dsp.mhz2hz(c.text()); if(hz<=0)throw new Exception("接收频率格式错误");table.setRxHz(i,hz);continue;}
            if("TXFrequency".equals(name)){long hz=Dsp.mhz2hz(c.text()); if(hz<=0)throw new Exception("发射频率格式错误");table.setTxHz(i,hz);continue;}
            if("ScanListRoamList".equals(name)&&c instanceof ScanCtrl){ScanCtrl sc=(ScanCtrl)c;RcdbChannel.setDigitalField(table,i,"ScanListRoamList",sc.value());RcdbChannel.setDigitalField(table,i,"UseScanListRoamList",sc.use());continue;}
            if("TXTimeoutTime".equals(name)){int seconds=c.value();RcdbChannel.setDigitalField(table,i,"TXTimeoutTime",Math.max(0,Math.min(255,Math.round(seconds/5.0f))));continue;}
            RcdbChannel.setDigitalField(table,i,name,c.value());
        }
    }

    private void failWrite(String msg){writeStage="";status.setText(msg);}
    private void showRebootDialog(){
        new AlertDialog.Builder(this).setTitle("写入完成")
            .setMessage("完整 RCDB 已写入设备，必须重启后生效。")
            .setCancelable(false)
            .setPositiveButton("立即重启",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){try{writeClient.reboot();}catch(Throwable t){status.setText("重启失败，请手动重启设备："+MainActivity.shortError(t));}}}).show();
    }
    @Override public void onConnected(){connected=true;runOnUiThread(new Runnable(){public void run(){if(writeStage.isEmpty())status.setText("系统写频服务已连接。");}});}
    @Override public void onError(final String message){connected=false;runOnUiThread(new Runnable(){public void run(){if(!writeStage.isEmpty())failWrite(message);}});}
    @Override public void onCallback(final int type,final String message,final int total,final int current){
        runOnUiThread(new Runnable(){public void run(){
            if(type==2&&"backup".equals(writeStage)){prepareWrite(message);return;}
            if(type==3&&!writeStage.isEmpty()){failWrite("完整备份失败");return;}
            if(type==48||type==45||type==49||type==8||type==21)status.setText("正在写频 "+(current>0&&total>0?current+"/"+total:"…"));
            else if(type==50||type==44){if("write".equals(writeStage)){writeStage="";status.setText("写入完成，请重启设备。");showRebootDialog();}}
            else if(type==47||type==51||type==52||type==7||type==12||type==25)failWrite("写频失败，类型 "+type);
        }});
    }
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(writeClient!=null)writeClient.close();super.onDestroy();}
    private static String stamp(){return new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.US).format(new java.util.Date());}
    private static int parseInt(String s,int d){try{return Integer.parseInt(s.trim());}catch(Throwable t){return d;}}
    private static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    private static String safe(String s){return s==null?"":s;}
}
















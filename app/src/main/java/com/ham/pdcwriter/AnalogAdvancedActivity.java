package com.ham.pdcwriter;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public class AnalogAdvancedActivity extends SwipeBackActivity implements CodeplugClient.Listener {
    private static final String PREFS = "pdc760_writer";
    private static final String LAST_BACKUP = "last_full_backup";
    private static final double[] CTCSS = {
        67.0,69.3,71.9,74.4,77.0,79.7,82.5,85.4,88.5,91.5,94.8,97.4,100.0,103.5,107.2,110.9,
        114.8,118.8,123.0,127.3,131.8,136.5,141.3,146.2,151.4,156.7,159.8,162.2,165.5,167.9,
        171.3,173.8,177.3,179.9,183.5,186.2,189.9,192.8,196.6,199.5,203.5,206.5,210.7,218.1,
        225.7,229.1,233.6,241.8,250.3,254.1
    };
    private final Handler handler = new Handler(Looper.getMainLooper());
    private CodeplugClient client;
    private int chIndex;
    private long origTxHz, origRxHz;
    private String alias = "";
    private String baseDir;
    private String pendingAction = "";
    private String backupPath = "";
    private String writeFolder = "";
    private boolean connected;
    private int origModeStatus;
    private Spinner rxToneType, txToneType, rxToneValue, txToneValue;
    private EditText rxDcs, txDcs;
    private EditText rxFrequency, txFrequency;
    private Spinner power, spacing, talkaround, rxOnly, autoScan, empDeEmp, compandor, scrambler, tailOption, tailRevert;
    private Spinner rxSquelch, monitorSquelch, changeSquelch, carrierSquelch;
    private Spinner txAdmit, autoResetMode, scanList, emergencySystem;
    private EditText timeout, preAlert, rekey, reset, autoResetTime;
    private final List<Object> scanRefs = new ArrayList<>();
    private final List<Object> emergencyRefs = new ArrayList<>();
    private TextView status;
    private Button saveButton;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chIndex = getIntent().getIntExtra("chIndex", -1);
        alias = safe(getIntent().getStringExtra("alias"));
        File ext = getExternalFilesDir(null);
        File base = new File(ext != null ? ext : getFilesDir(), "ARCH_PDC760_WRITER");
        if (!base.mkdirs() && !base.isDirectory()) base = new File(getFilesDir(), "ARCH_PDC760_WRITER");
        baseDir = base.getAbsolutePath();
        String last=getSharedPreferences(PREFS,MODE_PRIVATE).getString(LAST_BACKUP,"");
        if(last!=null&&last.length()>0){ File d=new File(last,"DMR"); if(d.isDirectory()) RcdbNameStore.setFallbackDir(d.getAbsolutePath()); }
        buildUi();
        client = new CodeplugClient(this, this);
        client.bind();
        loadValues();
    }

    private void buildUi() {
        LinearLayout root = UiKit.root(this);
        root.setPadding(dp(10), dp(8), dp(10), dp(7));
        TextView title = UiKit.text(this, "模拟信道完整参数", 21, UiKit.PRIMARY_DARK);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(title);
        root.addView(UiKit.text(this, alias + " · 信道 " + chIndex + " · 修改保存在工作区", 11, UiKit.MUTED));
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(form);

        form.addView(UiKit.sectionLabel(this, "基本参数"));
        rxFrequency=frequencyInput("例如 438.500000"); txFrequency=frequencyInput("例如 430.400000");
        row(form,"RX 接收频率（MHz）",rxFrequency); row(form,"TX 发射频率（MHz）",txFrequency);

        form.addView(UiKit.sectionLabel(this, "亚音"));
        rxToneType = spinner("关闭", "CTCSS", "DCS 正常", "DCS 反相");
        txToneType = spinner("关闭", "CTCSS", "DCS 正常", "DCS 反相");
        rxToneValue = new Spinner(this); txToneValue = new Spinner(this);
        List<String> tones = new ArrayList<>();
        for (double t : CTCSS) tones.add(String.format(Locale.US, "CTCSS %.1f Hz", t));
        adapter(rxToneValue, tones); adapter(txToneValue, tones);
        rxDcs = number("DCS 设备码值"); txDcs = number("DCS 设备码值");
        row(form, "RX 亚音类型", rxToneType); row(form, "RX CTCSS", rxToneValue); row(form, "RX DCS 码值", rxDcs);
        row(form, "TX 亚音类型", txToneType); row(form, "TX CTCSS", txToneValue); row(form, "TX DCS 码值", txDcs);

        form.addView(UiKit.sectionLabel(this, "功率与静噪"));
        power = spinner("低功率","中功率","高功率"); spacing = spinner("12.5 kHz","20 kHz","25 kHz");
        talkaround = yesNo(); rxOnly = yesNo(); autoScan = yesNo();
        rxSquelch=spinner("载波静噪","CTCSS / DCS 静噪"); monitorSquelch=spinner("载波静噪"); changeSquelch=spinner("使用接收静噪","使用监听静噪"); carrierSquelch=spinner("等级 0（关闭 / 最低）","等级 1","等级 2","等级 3（最高）");
        row(form,"发射功率",power); row(form,"信道间隔",spacing); row(form,"Talkaround",talkaround); row(form,"仅接收",rxOnly);
        row(form,"自动开始扫描",autoScan); row(form,"接收静噪模式",rxSquelch); row(form,"监听静噪模式",monitorSquelch);
        row(form,"切换静噪模式",changeSquelch); row(form,"载波静噪等级",carrierSquelch);

        form.addView(UiKit.sectionLabel(this, "发射与超时"));
        txAdmit=spinner("始终允许","信道空闲","哑音正确","哑音错误"); timeout=number("秒（如 30）"); preAlert=number("秒（如 10）"); rekey=number("秒（如 5）"); reset=number("秒（如 5）");
        row(form,"发射允许",txAdmit); row(form,"TX 超时（5秒步进）",timeout); row(form,"TOT 预警",preAlert);
        row(form,"TOT Rekey",rekey); row(form,"TOT Reset",reset);

        form.addView(UiKit.sectionLabel(this, "音频与尾音"));
        empDeEmp=yesNo(); compandor=yesNo(); scrambler=yesNo(); tailOption=yesNo(); tailRevert=yesNo();
        row(form,"预加重 / 去加重",empDeEmp); row(form,"压扩",compandor); row(form,"扰频",scrambler);
        row(form,"CTCSS 尾音反转选项",tailOption); row(form,"CTCSS 尾音反转",tailRevert);

        form.addView(UiKit.sectionLabel(this, "其他"));
        autoResetMode=spinner("禁用","载波覆盖","载波独立","手动覆盖"); autoResetTime=number("秒（如 30）"); scanList=new Spinner(this);
        emergencySystem=new Spinner(this); adapter(scanList,Arrays.asList("不使用扫描列表")); adapter(emergencySystem,Arrays.asList("不使用紧急系统"));
        row(form,"自动复位模式",autoResetMode); row(form,"自动复位时间",autoResetTime); row(form,"扫描列表",scanList);
        row(form,"紧急系统",emergencySystem);

        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        status = UiKit.status(this); root.addView(status);
        saveButton = UiKit.button(this, "保存到工作区（暂不写设备）", UiKit.OK);
        saveButton.setOnClickListener(new View.OnClickListener(){public void onClick(View v){confirmSave();}});
        root.addView(saveButton);
        setContentView(root);
        updateToneFields();
        rxToneType.setOnItemSelectedListener(new Select(){void changed(){updateToneFields();}});
        txToneType.setOnItemSelectedListener(new Select(){void changed(){updateToneFields();}});
    }

    private void loadValues() {
        status.setText("正在读取模拟信道参数…");
        new Thread(new Runnable(){public void run(){
            try {
                final RcdbWorkspace ws=RcdbWorkspace.get(AnalogAdvancedActivity.this);
                RcdbNameStore.setPrimaryDir(ws.dmrDir().getAbsolutePath());
                final RcdbChannel p=RcdbChannel.fromTable(ws.analogTable(),chIndex,false);
                for(String n:RcdbNameStore.scanNames()) scanRefs.add(Dsp.Named.scan(n));
                for(String n:RcdbNameStore.emergencyNames()) emergencyRefs.add(Dsp.Named.emergency(n));
                runOnUiThread(new Runnable(){public void run(){fillForm(p);busy(false,"已从 RCDB 工作区读取完整模拟信道参数。");}});
            } catch(final Throwable t) {
                runOnUiThread(new Runnable(){public void run(){status.setText("读取失败："+MainActivity.shortError(t));saveButton.setEnabled(false);}});
            }
        }},"pdc760-analog-load").start();
    }

    private void fillForm(RcdbChannel p) {
        String actual=p.getString("ChannelAlias"); if(actual.length()>0){alias=actual;}
        origTxHz=p.getLong("TXFrequency"); origRxHz=p.getLong("RXFrequency");
        rxFrequency.setText(String.format(Locale.US,"%.6f",origRxHz/1000000.0d)); txFrequency.setText(String.format(Locale.US,"%.6f",origTxHz/1000000.0d));
        setTone(rxToneType,rxToneValue,rxDcs,p.toneType(true),p.toneValue(true));
        setTone(txToneType,txToneValue,txDcs,p.toneType(false),p.toneValue(false));
        power.setSelection(clamp(p.getInt("PowerLevel"),0,2)); spacing.setSelection(clamp(p.getInt("ChannelSpacing"),0,2));
        talkaround.setSelection(clamp(p.getInt("TalkAround"),0,1)); rxOnly.setSelection(clamp(p.getInt("RXOnly"),0,1));
        autoScan.setSelection(clamp(p.getInt("AutoStartScan"),0,1)); empDeEmp.setSelection(clamp(p.getInt("EmpDeEmp"),0,1));
        compandor.setSelection(clamp(p.getInt("Compandor"),0,1)); scrambler.setSelection(clamp(p.getInt("Scrambler"),0,1));
        tailOption.setSelection(clamp(p.getInt("CTCSSTailRevertOption"),0,1)); tailRevert.setSelection(clamp(p.getInt("CTCSTailRevert"),0,1));
        select(rxSquelch,p.getInt("RXSquelchMode")); select(monitorSquelch,p.getInt("MonitorSquelchMode")); select(changeSquelch,p.getInt("ChannelChangeSquelchMode"));
        select(carrierSquelch,p.getInt("CarrierSquelchLevel")); select(txAdmit,p.getInt("TXAdmit")); origModeStatus=p.getInt("ChannelModeStatus"); text(timeout,p.txTimeoutSeconds());
        text(preAlert,p.getInt("TOTPreAlertTime")); text(rekey,p.getInt("TOTReKeyTime")); text(reset,p.getInt("TOTResetTime"));
        select(autoResetMode,p.getInt("AutoResetMode")); text(autoResetTime,p.getInt("AutoResetTime")); rebuildScan(p.getInt("ScanList"));
        rebuildEmergency(p.getInt("EmergencySystem")); updateToneFields();
    }

    private void confirmSave() {
        new AlertDialog.Builder(this).setTitle("保存到 RCDB 工作区")
            .setMessage("只修改本机工作区中的 "+alias+"，不会立即写设备，也不会重启。\n\n全部信道编辑完成后，回到主界面统一写入。")
            .setPositiveButton("保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){saveWorkspace();}})
            .setNegativeButton("取消",null).show();
    }

    private void saveWorkspace() {
        busy(true,"正在保存到 RCDB 工作区…");
        new Thread(new Runnable(){public void run(){
            try{
                RcdbWorkspace ws=RcdbWorkspace.get(AnalogAdvancedActivity.this);
                RcdbFile table=ws.analogTable();
                applyValues(table,chIndex);
                ws.saveAnalogChannel(chIndex);
                runOnUiThread(new Runnable(){public void run(){
                    android.widget.Toast.makeText(AnalogAdvancedActivity.this,"已保存到工作区，尚未写入设备",android.widget.Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);finish();
                }});
            }catch(final Throwable t){runOnUiThread(new Runnable(){public void run(){busy(false,"保存到工作区失败："+MainActivity.shortError(t));}});}
        }},"pdc760-analog-workspace").start();
    }

    private void prepareAndWrite() {
        pendingAction="prepare"; busy(true,"正在生成完整写频数据…");
        handler.postDelayed(new Runnable(){public void run(){if("prepare".equals(pendingAction)||"write".equals(pendingAction)) fail("写频操作超时");}},180000);
        new Thread(new Runnable(){public void run(){
            try {
                File source=new File(backupPath,"DMR"); if(!source.isDirectory())throw new Exception("备份缺少 DMR 目录");
                writeFolder=baseDir+"/write/analog-"+stamp(); File target=new File(writeFolder); RcdbFile.copyTree(source,target);
                File table=new File(target,"DMR_C_AChannel"); RcdbFile r=RcdbFile.read(table,RcdbFile.ANALOG_RECORD);
                int recordIndex=resolveAnalogRecord(r);
                String got=r.alias(recordIndex); if(!alias.isEmpty()&&!got.equals(alias))throw new Exception("信道顺序不一致："+got);
                applyValues(r,recordIndex); r.write(table);
                runOnUiThread(new Runnable(){public void run(){pendingAction="write";status.setText("正在进入写频模式并写入，请勿操作设备…");try{client.programFolder(writeFolder);}catch(Throwable t){fail("启动写频失败："+MainActivity.shortError(t));}}});
            } catch(final Throwable t){failOnUi("生成写频数据失败："+MainActivity.shortError(t));}
        }},"pdc760-analog-prepare").start();
    }

    private int resolveAnalogRecord(RcdbFile r){
        if(chIndex<0||chIndex>=r.count())throw new IllegalArgumentException("RCDB 模拟信道索引越界");
        return chIndex;
    }
    private void applyValues(RcdbFile r,int i) throws Exception {
        long rxHz=Dsp.mhz2hz(rxFrequency.getText().toString()); long txHz=Dsp.mhz2hz(txFrequency.getText().toString());
        if(rxHz<=0||txHz<=0)throw new Exception("接收或发射频率格式错误");
        r.setRxHz(i,rxHz); r.setTxHz(i,txHz);
        int[] rxTone=toneSelection(rxToneType,rxToneValue,rxDcs); r.setTone(i,true,rxTone[0],rxTone[1]);
        int[] txTone=toneSelection(txToneType,txToneValue,txDcs); r.setTone(i,false,txTone[0],txTone[1]);
        r.setBits(i,33,0,2,power.getSelectedItemPosition()); r.setBits(i,33,3,2,spacing.getSelectedItemPosition()); r.setBits(i,33,2,1,talkaround.getSelectedItemPosition());
        r.setBits(i,60,4,1,rxOnly.getSelectedItemPosition()); r.setBits(i,60,0,1,autoScan.getSelectedItemPosition());
        r.setBits(i,60,1,1,empDeEmp.getSelectedItemPosition()); r.setBits(i,60,2,1,compandor.getSelectedItemPosition()); r.setBits(i,60,3,1,scrambler.getSelectedItemPosition());
        r.setBits(i,61,0,1,tailOption.getSelectedItemPosition()); r.setBits(i,61,1,1,tailRevert.getSelectedItemPosition());
        r.setBits(i,48,0,8,rxSquelch.getSelectedItemPosition()); r.setBits(i,49,0,8,monitorSquelch.getSelectedItemPosition()); r.setBits(i,50,0,8,changeSquelch.getSelectedItemPosition());
        r.setBits(i,51,0,2,carrierSquelch.getSelectedItemPosition()); r.setBits(i,52,0,8,txAdmit.getSelectedItemPosition()); r.setBits(i,53,0,8,timeoutRaw(timeout));
        r.setBits(i,54,0,8,val(preAlert,0,255)); r.setBits(i,55,0,8,val(rekey,0,255)); r.setBits(i,56,0,8,val(reset,0,255));
        r.setBits(i,57,0,8,autoResetMode.getSelectedItemPosition()); r.setBits(i,58,0,8,val(autoResetTime,0,255)); r.setBits(i,59,0,8,scanList.getSelectedItemPosition());
        r.setBits(i,62,0,8,origModeStatus); r.setBits(i,63,0,8,emergencySystem.getSelectedItemPosition());
    }


    private void showRebootDialog() {
        new AlertDialog.Builder(this).setTitle("写入完成")
            .setMessage("全部配置已写入设备。必须重启后才能生效。\n\n重启期间对讲功能会暂时停止。")
            .setCancelable(false)
            .setPositiveButton("立即重启",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                status.setText("正在重启设备…");
                try{client.reboot();}catch(Throwable t){fail("重启失败，请手动重启设备："+MainActivity.shortError(t));}
            }}).show();
    }

    private void updateToneFields() {
        int rx=rxToneType==null?0:rxToneType.getSelectedItemPosition();
        int tx=txToneType==null?0:txToneType.getSelectedItemPosition();
        if(rxToneValue!=null)rxToneValue.setVisibility(rx==1?View.VISIBLE:View.GONE);
        if(txToneValue!=null)txToneValue.setVisibility(tx==1?View.VISIBLE:View.GONE);
        if(rxDcs!=null)rxDcs.setVisibility(rx>=2?View.VISIBLE:View.GONE);
        if(txDcs!=null)txDcs.setVisibility(tx>=2?View.VISIBLE:View.GONE);
    }

    private void setTone(Spinner type,Spinner tone,EditText dcs,int t,int v) {
        if(t==0&&v==0){type.setSelection(0);return;}
        int pos=t==0?1:t==1?2:3; type.setSelection(pos);
        if(t==0){int best=0;for(int i=0;i<CTCSS.length;i++)if(Math.abs(CTCSS[i]*10-v)<Math.abs(CTCSS[best]*10-v))best=i;tone.setSelection(best);}else text(dcs,v);
    }
    private int[] toneSelection(Spinner type,Spinner tone,EditText dcs){
        int pos=type.getSelectedItemPosition();
        if(pos==0)return new int[]{0,0};
        if(pos==1)return new int[]{0,(int)Math.round(CTCSS[Math.max(0,tone.getSelectedItemPosition())]*10.0d)};
        if(pos==2)return new int[]{1,val(dcs,0,4095)};
        return new int[]{2,val(dcs,0,4095)};
    }
    private int timeoutRaw(EditText e){int seconds=val(e,0,1275);return clamp(Math.round(seconds/5.0f),0,255);}
    private int val(EditText e,int min,int max){try{return clamp(Integer.parseInt(e.getText().toString().trim()),min,max);}catch(Throwable t){return min;}}
    private void busy(boolean b,String msg){saveButton.setEnabled(!b&&connected);if(msg!=null)status.setText(msg);}
    private void fail(String msg){pendingAction="";busy(false,msg);}
    private void failOnUi(final String msg){runOnUiThread(new Runnable(){public void run(){fail(msg);}});}

    @Override public void onConnected(){connected=true;runOnUiThread(new Runnable(){public void run(){if("names".equals(pendingAction))busy(true,"正在读取列表名称…");else busy(false,"系统写频服务已连接。");}});}
    @Override public void onError(final String message){runOnUiThread(new Runnable(){public void run(){fail(message);}});}
    @Override public void onCallback(final int type,final String message,final int total,final int current){runOnUiThread(new Runnable(){public void run(){
        if(type==2&&"backup".equals(pendingAction)){pendingAction="prepare";prepareAndWrite();}
        else if(type==3&&"backup".equals(pendingAction))fail("完整备份失败");
        else if(type==48||type==45||type==49||type==8||type==21)status.setText("正在写频 "+(current>0&&total>0?current+"/"+total:"…"));
        else if(type==50||type==44){
            if("restore".equals(pendingAction)){pendingAction="";busy(false,"已恢复写入前完整备份，请重启设备。");}
            else if("write".equals(pendingAction)){pendingAction="";busy(false,"写入完成，设备配置需要重启后生效。");showRebootDialog();}
        }
        else if(type==47||type==51||type==52||type==7||type==12||type==25)fail("写频失败，类型 "+type);
    }});}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(client!=null)client.close();super.onDestroy();}

    private EditText frequencyInput(String hint){EditText e=UiKit.input(this,hint,"",false);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setEnabled(true);e.setFocusable(true);e.setFocusableInTouchMode(true);e.setClickable(true);e.setSelectAllOnFocus(true);return e;}
    private Spinner spinner(String... items){Spinner s=new Spinner(this);adapter(s,Arrays.asList(items));return s;}
    private Spinner yesNo(){return spinner("关闭","开启");}
    private void adapter(Spinner s,List<String> items){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
    private EditText number(String hint){EditText e=UiKit.input(this,hint,"",true);e.setInputType(InputType.TYPE_CLASS_NUMBER);return e;}
    private void row(LinearLayout form,String label,View control){
        LinearLayout line=UiKit.row(this);
        line.setBackground(UiKit.rounded(0xfff8fafc,8,this));
        line.setPadding(dp(8),dp(4),dp(4),dp(4));
        TextView text=UiKit.text(this,label,12,UiKit.PRIMARY_DARK);
        text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        line.addView(text,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,0.75f));
        line.addView(control,new LinearLayout.LayoutParams(0,dp(46),1.35f));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,dp(3),0,0); form.addView(line,lp);
    }
    private void select(Spinner s,int v){if(s!=null&&s.getAdapter()!=null)s.setSelection(clamp(v,0,s.getAdapter().getCount()-1));}
    private void rebuildScan(int current){
        List<String> labels=new ArrayList<>(); labels.add("不使用扫描列表");
        for(Object o:scanRefs)labels.add(Dsp.gs(o,"ScanListAlias"));
        if(current>scanRefs.size())labels.add("保留当前值（"+current+"）");
        adapter(scanList,labels); select(scanList,current);
    }
    private void rebuildEmergency(int current){
        List<String> labels=new ArrayList<>(); labels.add("不使用紧急系统");
        for(Object o:emergencyRefs)labels.add(Dsp.gs(o,"EmergencySystemAlias"));
        if(current>emergencyRefs.size())labels.add("保留当前值（"+current+"）");
        adapter(emergencySystem,labels); select(emergencySystem,current);
    }
    private void text(EditText e,int v){if(e!=null)e.setText(String.valueOf(v));}
    private int dp(int v){return UiKit.dp(this,v);} private static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));} private static String safe(String s){return s==null?"":s;}
    private static String stamp(){return new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());}
    private abstract class Select implements AdapterView.OnItemSelectedListener{public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){changed();}abstract void changed();}
}





















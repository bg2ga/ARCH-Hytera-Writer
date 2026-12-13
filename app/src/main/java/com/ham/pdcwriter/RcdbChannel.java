package com.ham.pdcwriter;

import android.content.Context;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/** Exact channel view backed by the device RCDB files, never by live DSP parameters. */
public final class RcdbChannel {
    public static final int DIGITAL_RECORD = 72;
    public static final int ANALOG_RECORD = 64;
    private static final String DEVICE_DIR = "/rcdb/DMR";
    private static final String PREFS = "pdc760_writer";
    private static final String LAST_BACKUP = "last_full_backup";

    private static final class Field {
        final int offset, start, length;
        Field(int offset, int start, int length) { this.offset=offset; this.start=start; this.length=length; }
    }

    private static final Map<String,Field> DIGITAL = new LinkedHashMap<>();
    private static final Map<String,Field> ANALOG = new LinkedHashMap<>();
    static {
        d("PowerLevel",33,0,2); d("TalkAround",33,2,1); d("VOX",33,3,1); d("SpecialFrame",33,4,1);
        d("PTrunkingDesignedTXSlot",33,5,2); d("QuickGPS",33,7,1);
        d("TXAdmit",44,0,8); d("TXTimeoutTime",45,0,8); d("TOTPrealertTime",46,0,8);
        d("TOTRekeyTime",47,0,8); d("TOTResetTime",48,0,8); d("ColorCode",49,0,4);
        d("PrivateCallConfirmed",49,4,1); d("EnhancedChannelAccess",49,5,1);
        d("ReliablePriorityInterruptTransmit",49,6,1); d("EmergencyAlarmAck",49,7,1);
        d("RXGroupList",50,0,16); d("TXContactsID",52,0,32); d("CallType",56,0,8);
        d("ScanListRoamList",57,0,8); d("AutoStartScanRoam",58,0,1); d("SlotOperation",58,1,2);
        d("UseScanListRoamList",58,3,2); d("ChannelModeStatus",59,0,8);
        d("Encrypt",60,0,1); d("EncryptType",60,1,1); d("RandomKeyEncrypt",60,2,1);
        d("MultiKeyDecrypt",60,3,1); d("RXOnly",60,4,1); d("PriorDigitalCHScan",60,5,1);
        d("EncryptKey",61,0,8); d("InCallTXAdmit",62,0,8); d("EmergencySystem",63,0,8);
        d("TimingLeaderPreference",64,0,2); d("OvertheAirEncryptType",64,2,3);
        d("OnlyReceiveEncryptAir",64,5,1); d("PriorityInterruptEncode",64,6,1);
        d("PriorityInterruptDecode",64,7,1); d("OvertheAirEncryptKeyNumber",65,0,8);
        d("PhoneSystem",66,0,8); d("PriorDigitalCHScanList",67,0,8);
        d("RRSChannel",68,0,16); d("LocationInfoRevertChannel",70,0,16);

        a("PowerLevel",33,0,2); a("TalkAround",33,2,1); a("ChannelSpacing",33,3,2); a("VOX",33,5,1);
        a("RXSquelchMode",48,0,8); a("MonitorSquelchMode",49,0,8);
        a("ChannelChangeSquelchMode",50,0,8); a("CarrierSquelchLevel",51,0,2);
        a("TXAdmit",52,0,8); a("TXTimeOutTime",53,0,8); a("TOTPreAlertTime",54,0,8);
        a("TOTReKeyTime",55,0,8); a("TOTResetTime",56,0,8); a("AutoResetMode",57,0,8);
        a("AutoResetTime",58,0,8); a("ScanList",59,0,8); a("AutoStartScan",60,0,1);
        a("EmpDeEmp",60,1,1); a("Compandor",60,2,1); a("Scrambler",60,3,1);
        a("RXOnly",60,4,1); a("CTCSSTailRevertOption",61,0,1); a("CTCSTailRevert",61,1,1);
        a("ChannelModeStatus",62,0,8); a("EmergencySystem",63,0,8);
    }
    private static void d(String n,int o,int s,int l){DIGITAL.put(n,new Field(o,s,l));}
    private static void a(String n,int o,int s,int l){ANALOG.put(n,new Field(o,s,l));}

    private final RcdbFile table;
    private final int index;
    private final boolean digital;

    private RcdbChannel(RcdbFile table,int index,boolean digital) {
        this.table=table; this.index=index; this.digital=digital;
    }

    public static RcdbChannel fromTable(RcdbFile table,int index,boolean digital) throws Exception {
        if(table==null||index<0||index>=table.count())throw new Exception("RCDB 信道索引越界: "+index);
        return new RcdbChannel(table,index,digital);
    }
    public static RcdbChannel digital(Context context,int index) throws Exception {
        return new RcdbChannel(readTable(context,true),requireIndex(context,true,index),true);
    }
    public static RcdbChannel analog(Context context,int index) throws Exception {
        return new RcdbChannel(readTable(context,false),requireIndex(context,false,index),false);
    }
    public static RcdbFile digitalTable(Context context) throws Exception { return readTable(context,true); }
    public static RcdbFile analogTable(Context context) throws Exception { return readTable(context,false); }

    public int index(){return index;}
    public boolean isDigital(){return digital;}
    public String getString(String name){
        if("ChannelAlias".equals(name))return table.alias(index);
        return "";
    }
    public int getInt(String name){
        if("ChannelAlias".equals(name))return 0;
        if(digital&&("RXCTCorCDCType".equals(name)||"TXCTCorCDCType".equals(name)))return 0;
        Field f=(digital?DIGITAL:ANALOG).get(name);
        if(f==null)throw new IllegalArgumentException("RCDB 未定义字段: "+name);
        return table.getBits(index,f.offset,f.start,f.length);
    }
    public long getLong(String name){
        if("RXFrequency".equals(name))return table.rxHz(index);
        if("TXFrequency".equals(name))return table.txHz(index);
        return getInt(name);
    }
    public void setString(String name,String value){
        if(!"ChannelAlias".equals(name))throw new IllegalArgumentException("RCDB 文本字段: "+name);
        table.setAlias(index,ChineseText.toDevice(value));
    }
    public void setInt(String name,int value){
        Field f=(digital?DIGITAL:ANALOG).get(name);
        if(f==null)throw new IllegalArgumentException("RCDB 未定义字段: "+name);
        table.setBits(index,f.offset,f.start,f.length,value);
    }
    public void setLong(String name,long value){
        if("RXFrequency".equals(name)){table.setRxHz(index,value);return;}
        if("TXFrequency".equals(name)){table.setTxHz(index,value);return;}
        setInt(name,(int)value);
    }
    public int rawTxTimeout(){
        if(digital)return getInt("TXTimeoutTime");
        return getInt("TXTimeOutTime");
    }
    public int txTimeoutSeconds(){ return rawTxTimeout()*5; }
    public void setRawTxTimeout(int raw){
        if(digital)setInt("TXTimeoutTime",raw); else setInt("TXTimeOutTime",raw);
    }
    public void setTxTimeoutSeconds(int seconds){ setRawTxTimeout(Math.max(0,Math.round(seconds/5.0f))); }
    public int toneType(boolean rx){ return table.toneType(index,rx); }
    public int toneValue(boolean rx){ return table.toneValue(index,rx); }
    public void setTone(boolean rx,int type,int value){ table.setTone(index,rx,type,value); }

    public static void setDigitalField(RcdbFile table,int index,String name,int value){
        Field f=DIGITAL.get(name); if(f==null)throw new IllegalArgumentException("RCDB 未定义数字字段: "+name);
        table.setBits(index,f.offset,f.start,f.length,value);
    }
    public static void setAnalogField(RcdbFile table,int index,String name,int value){
        Field f=ANALOG.get(name); if(f==null)throw new IllegalArgumentException("RCDB 未定义模拟字段: "+name);
        table.setBits(index,f.offset,f.start,f.length,value);
    }

    private static int requireIndex(Context context,boolean digital,int requested) throws Exception {
        RcdbFile t=readTable(context,digital);
        if(requested>=0&&requested<t.count())return requested;
        throw new Exception("RCDB "+(digital?"数字":"模拟")+"信道索引越界: "+requested+"/"+t.count());
    }

    private static RcdbFile readTable(Context context,boolean digital) throws Exception {
        int size=digital?DIGITAL_RECORD:ANALOG_RECORD;
        String[] names=digital?new String[]{"DMR_C_DChannel","QEU_C_DChannel"}:new String[]{"DMR_C_AChannel","QEU_C_AChannel"};
        for(String name:names){
            File f=new File(DEVICE_DIR,name);
            if(f.isFile())return RcdbFile.read(f,size);
        }
        String last=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(LAST_BACKUP,"");
        for(String name:names){
            File f=new File(new File(last,"DMR"),name);
            if(f.isFile())return RcdbFile.read(f,size);
        }
        throw new Exception("未找到设备 RCDB "+(digital?"数字":"模拟")+"信道表；请确认 /rcdb/DMR 可读");
    }
}

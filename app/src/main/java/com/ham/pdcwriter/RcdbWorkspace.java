package com.ham.pdcwriter;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** One in-memory RCDB workspace used for multi-channel editing and one final write. */
public final class RcdbWorkspace {
    public static final int DIGITAL_RECORD = 72;
    public static final int ANALOG_RECORD = 64;
    public static final int ZONE_RECORD = 2570;
    public static final int ZONE_ALIAS_RECORD = 40;
    public static final int CONTACT_RECORD = 40;
    public static final int SCAN_CONFIG_RECORD = 52;
    public static final int SCAN_LIST_RECORD = 330;
    private static final int ZONE_DATA_OFFSET = 1546;
    private static final String DEVICE_DMR = "/rcdb/DMR";
    private static volatile RcdbWorkspace instance;

    public static final class Member {
        public final int channelIndex;
        public final int channelType;
        Member(int channelIndex,int channelType){this.channelIndex=channelIndex;this.channelType=channelType;}
    }

    private final Context context;
    private final File root;
    private final File dmr;
    private RcdbFile digital;
    private RcdbFile analog;
    private RcdbFile zones;
    private RcdbFile zoneAliases;
    private RcdbFile contacts;
    private RcdbFile scanConfigs;
    private RcdbFile scanLists;
    private RcdbFile presetChannels;
    private byte[] config;
    private byte[] hardwareTable;
    private byte[] uiTable;
    private boolean loaded;
    private long loadedAt;
    private final Set<String> edits = new LinkedHashSet<>();

    private RcdbWorkspace(Context context) {
        this.context=context.getApplicationContext();
        File ext=context.getExternalFilesDir(null);
        File base=new File(ext!=null?ext:context.getFilesDir(),"ARCH_PDC760_WRITER");
        root=new File(base,"workspace");
        dmr=new File(root,"DMR");
    }

    public static RcdbWorkspace get(Context context) {
        RcdbWorkspace local=instance;
        if(local==null){
            synchronized(RcdbWorkspace.class){
                local=instance;
                if(local==null){local=new RcdbWorkspace(context);instance=local;}
            }
        }
        return local;
    }

    public synchronized void loadFromDevice() throws Exception { loadFromDirectory(new File(DEVICE_DMR)); }

    public synchronized void loadFromDirectory(File source) throws Exception {
        if(source==null||!source.isDirectory())throw new Exception("RCDB 备份目录不存在: "+source);
        File temp=new File(root.getParentFile(),"workspace-new");
        deleteTree(temp);
        if(!temp.mkdirs())throw new Exception("无法创建 RCDB 工作区");
        File tempDmr=new File(temp,"DMR");
        if(!tempDmr.mkdirs()&&!tempDmr.isDirectory())throw new Exception("无法创建 RCDB DMR 目录");
        File[] files=source.listFiles();
        if(files==null||files.length==0)throw new Exception("设备 RCDB 目录为空");
        int copied=0;
        for(File f:files){
            if(f.isFile()){copyFile(f,new File(tempDmr,f.getName()));copied++;}
        }
        if(copied<10)throw new Exception("RCDB 文件数量异常: "+copied);

        RcdbFile nextDigital=readRequired(tempDmr,new String[]{"DMR_C_DChannel","QEU_C_DChannel"},DIGITAL_RECORD);
        RcdbFile nextAnalog=readRequired(tempDmr,new String[]{"DMR_C_AChannel","QEU_C_AChannel"},ANALOG_RECORD);
        RcdbFile nextZones=readRequired(tempDmr,new String[]{"DMR_C_Zone","QEU_C_Zone"},ZONE_RECORD);
        RcdbFile nextAliases=readRequired(tempDmr,new String[]{"DMR_C_ZoneAlias","QEU_C_ZoneAlias"},ZONE_ALIAS_RECORD);
        RcdbFile nextContacts=readRequired(tempDmr,new String[]{"DMR_C_DContact","QEU_C_DContact"},CONTACT_RECORD);
        RcdbFile nextScanConfigs=readRequired(tempDmr,new String[]{"DMR_C_ScanConfig","QEU_C_ScanConfig"},SCAN_CONFIG_RECORD);
        RcdbFile nextScanLists=readRequired(tempDmr,new String[]{"DMR_C_ScanList","QEU_C_ScanList"},SCAN_LIST_RECORD);
        RcdbFile nextPresetChannels=readOptional(tempDmr,new String[]{"DMR_C_PresetChannel","QEU_C_PresetChannel"},8);
        byte[] nextConfig=readRawOptional(tempDmr,new String[]{"DMR_C_Config","QEU_C_Config"});
        byte[] nextHardware=readRawOptional(tempDmr,new String[]{"Comm_Hardware"});
        byte[] nextUi=readRawOptional(tempDmr,new String[]{"Comm_UI"});

        deleteTree(root);
        if(!temp.renameTo(root)){
            copyTree(temp,root);
            deleteTree(temp);
        }
        digital=nextDigital; analog=nextAnalog; zones=nextZones; zoneAliases=nextAliases; contacts=nextContacts; scanConfigs=nextScanConfigs; scanLists=nextScanLists; presetChannels=nextPresetChannels; config=nextConfig; hardwareTable=nextHardware; uiTable=nextUi;
        loaded=true; loadedAt=System.currentTimeMillis(); edits.clear();
        digital.write(new File(dmr,"DMR_C_DChannel"));
        analog.write(new File(dmr,"DMR_C_AChannel"));
        zones.write(new File(dmr,"DMR_C_Zone"));
        zoneAliases.write(new File(dmr,"DMR_C_ZoneAlias"));
        contacts.write(new File(dmr,"DMR_C_DContact"));
        scanConfigs.write(new File(dmr,"DMR_C_ScanConfig"));
        scanLists.write(new File(dmr,"DMR_C_ScanList"));
    }

    public synchronized RcdbFile contactsTable() throws Exception {ensureLoaded();return contacts;}
    public synchronized RcdbFile scanConfigTable() throws Exception {ensureLoaded();return scanConfigs;}
    public synchronized RcdbFile scanListTable() throws Exception {ensureLoaded();return scanLists;}
    public synchronized void saveContacts() throws Exception {contacts.write(new File(dmr,"DMR_C_DContact"));edits.add("CONTACT");}
    public synchronized void saveScanGroups() throws Exception {scanConfigs.write(new File(dmr,"DMR_C_ScanConfig"));scanLists.write(new File(dmr,"DMR_C_ScanList"));edits.add("SCAN");}
    public synchronized int addZone(String name) throws Exception {
        ensureLoaded(); if(name==null||name.trim().isEmpty())throw new Exception("区域名称不能为空");
        byte[] zr=zones.count()>0?zones.record(zones.count()-1):new byte[ZONE_RECORD];byte[] ar=zoneAliases.count()>0?zoneAliases.record(zoneAliases.count()-1):new byte[ZONE_ALIAS_RECORD];
        zones.appendRecord(zr);zoneAliases.appendRecord(ar);int index=zones.count()-1;zones.setBits(index,0,0,16,index);zones.setBits(index,4,0,16,0);zoneAliases.setAlias(index,ChineseText.toDevice(name.trim()));
        zones.write(new File(dmr,"DMR_C_Zone"));zoneAliases.write(new File(dmr,"DMR_C_ZoneAlias"));edits.add("ZONE");return index;
    }
    public synchronized void deleteZone(int zoneIndex) throws Exception {
        ensureLoaded();
        if(zoneIndex<0||zoneIndex>=zones.count())throw new Exception("区域索引无效");
        if(zones.count()<=1)throw new Exception("至少需要保留一个区域");
        if(zoneAliases.count()!=zones.count())throw new Exception("区域与区域名称数量不一致，已停止删除");
        if(presetChannels==null||config==null)throw new Exception("缺少预设信道或区域配置表，已停止删除");
        remapZoneReferences(zoneIndex);
        zones.removeRecord(zoneIndex);
        zoneAliases.removeRecord(zoneIndex);
        for(int i=zoneIndex;i<zones.count();i++)zones.setBits(i,0,0,16,i);
        zones.write(new File(dmr,"DMR_C_Zone"));
        zoneAliases.write(new File(dmr,"DMR_C_ZoneAlias"));
        presetChannels.write(new File(dmr,"DMR_C_PresetChannel"));
        writeConfig();
        edits.add("DELETE:ZONE:"+zoneIndex);
    }
    private void remapZoneReferences(int removedZone)throws Exception{
        for(int i=0;i<presetChannels.count();i++){
            int zone=presetChannels.getBits(i,0,0,16);
            if(zone==removedZone){
                presetChannels.setBits(i,0,0,16,65535);
                presetChannels.setBits(i,2,0,16,65535);
            }else if(zone!=65535&&zone>removedZone){
                presetChannels.setBits(i,0,0,16,zone-1);
            }
        }
        if(config.length<238)throw new Exception("整机区域配置表长度异常，已停止删除");
        int currentZone=getU16(config,234);
        if(currentZone==removedZone)putU16(config,234,0);
        else if(currentZone!=65535&&currentZone>removedZone)putU16(config,234,currentZone-1);
        putU16(config,236,0);
        for(int i=16;i<20;i++)config[i]=0;
    }
    private void writeConfig()throws Exception{
        RcdbChecksum.refresh(config);
        FileOutputStream out=new FileOutputStream(new File(dmr,"DMR_C_Config"));
        try{out.write(config);}finally{out.close();}
    }
    public synchronized ProgramKeyConfig.Snapshot readProgramKeys()throws Exception{
        ensureLoaded();
        if(hardwareTable==null||uiTable==null)throw new Exception("当前工作区缺少可编程按键配置表");
        byte[] hardwareBlock=RcdbBlocks.blockData(hardwareTable,ProgramKeyConfig.HARDWARE_BLOCK);
        byte[] uiBlock=RcdbBlocks.blockData(uiTable,ProgramKeyConfig.UI_BLOCK);
        if(hardwareBlock.length!=ProgramKeyConfig.HARDWARE_BLOCK_SIZE)throw new Exception("可编程按键块尺寸不受支持: "+hardwareBlock.length);
        if(uiBlock.length!=ProgramKeyConfig.UI_BLOCK_SIZE)throw new Exception("同步锁定块尺寸不受支持: "+uiBlock.length);
        return ProgramKeyConfig.read(hardwareBlock,uiBlock);
    }
    public synchronized void saveProgramKeys(int[] functions,int longPressDuration,int sk1LongPressDuration,boolean[] locks)throws Exception{
        ensureLoaded();
        if(hardwareTable==null||uiTable==null)throw new Exception("当前工作区缺少可编程按键配置表");
        byte[] nextHardware=hardwareTable.clone();
        byte[] nextUi=uiTable.clone();
        byte[] hardwareBlock=RcdbBlocks.blockData(nextHardware,ProgramKeyConfig.HARDWARE_BLOCK);
        byte[] uiBlock=RcdbBlocks.blockData(nextUi,ProgramKeyConfig.UI_BLOCK);
        if(hardwareBlock.length!=ProgramKeyConfig.HARDWARE_BLOCK_SIZE)throw new Exception("可编程按键块尺寸不受支持: "+hardwareBlock.length);
        if(uiBlock.length!=ProgramKeyConfig.UI_BLOCK_SIZE)throw new Exception("同步锁定块尺寸不受支持: "+uiBlock.length);
        ProgramKeyConfig.write(hardwareBlock,uiBlock,functions,longPressDuration,sk1LongPressDuration,locks);
        RcdbBlocks.putBlockData(nextHardware,ProgramKeyConfig.HARDWARE_BLOCK,hardwareBlock);
        RcdbBlocks.putBlockData(nextUi,ProgramKeyConfig.UI_BLOCK,uiBlock);
        RcdbBlocks.finish(nextHardware);
        RcdbBlocks.finish(nextUi);
        writeBytes(new File(dmr,"Comm_Hardware"),nextHardware);
        writeBytes(new File(dmr,"Comm_UI"),nextUi);
        hardwareTable=nextHardware; uiTable=nextUi;
        edits.add("PROGRAM_KEYS");
    }
    public synchronized void addExistingChannelToZone(int zoneIndex,int type,int channelIndex) throws Exception {
        ensureLoaded();addZoneMember(zoneIndex,channelIndex,type);edits.add("ZONE");
    }
    public synchronized int addChannel(int type,int zoneIndex,String name,long rxHz,long txHz) throws Exception {
        ensureLoaded(); RcdbFile table=type==1?analog:digital; byte[] template;
        if(table.count()>0)template=table.record(table.count()-1);else template=new byte[type==1?ANALOG_RECORD:DIGITAL_RECORD];
        table.appendRecord(template); int index=table.count()-1; table.setAlias(index,name); table.setRxHz(index,rxHz); table.setTxHz(index,txHz);
        if(type==1)RcdbChannel.setAnalogField(table,index,"PowerLevel",2);else{RcdbChannel.setDigitalField(table,index,"PowerLevel",2);RcdbChannel.setDigitalField(table,index,"ColorCode",1);RcdbChannel.setDigitalField(table,index,"SlotOperation",0);}
        if(type==1)analog.write(new File(dmr,"DMR_C_AChannel"));else digital.write(new File(dmr,"DMR_C_DChannel"));
        addZoneMember(zoneIndex,index,type); markDirty((type==1?"A:":"D:")+index); return index;
    }
    public synchronized void deleteChannel(int type,int index) throws Exception {
        ensureLoaded(); int removedRef=index+1; RcdbFile table=type==1?analog:digital;
        for(int z=0;z<zones.count();z++)removeZoneMember(z,removedRef,type,true);
        if(type==0)for(int i=0;i<digital.count();i++)remapDigitalRefs(i,removedRef);
        remapScanListRefs(removedRef);
        table.removeRecord(index);
        if(type==1)analog.write(new File(dmr,"DMR_C_AChannel"));else digital.write(new File(dmr,"DMR_C_DChannel"));
        zones.write(new File(dmr,"DMR_C_Zone")); scanLists.write(new File(dmr,"DMR_C_ScanList"));
        edits.add("DELETE:"+(type==1?"A:":"D:")+index);
    }
    private void addZoneMember(int zoneIndex,int channelIndex,int type)throws Exception{
        int count=zones.getBits(zoneIndex,4,0,16); int max=(ZONE_RECORD-ZONE_DATA_OFFSET)/4; if(count>=max)throw new Exception("目标区域信道已满");
        for(int i=0;i<count;i++){int off=ZONE_DATA_OFFSET+i*4;if(zones.getBits(zoneIndex,off,0,16)==channelIndex+1&&zones.getBits(zoneIndex,off+2,0,16)==type)return;}
        int off=ZONE_DATA_OFFSET+count*4; zones.setBits(zoneIndex,off,0,16,channelIndex+1);zones.setBits(zoneIndex,off+2,0,16,type);zones.setBits(zoneIndex,4,0,16,count+1);zones.write(new File(dmr,"DMR_C_Zone"));
    }
    private void removeZoneMember(int zoneIndex,int removedRef,int type,boolean remap)throws Exception{
        int count=zones.getBits(zoneIndex,4,0,16);int w=0;
        for(int i=0;i<count;i++){int src=ZONE_DATA_OFFSET+i*4;int ref=zones.getBits(zoneIndex,src,0,16);int t=zones.getBits(zoneIndex,src+2,0,16);
            if(ref==removedRef&&t==type)continue; if(remap&&ref>removedRef)ref--; int dst=ZONE_DATA_OFFSET+w*4;zones.setBits(zoneIndex,dst,0,16,ref);zones.setBits(zoneIndex,dst+2,0,16,t);w++;}
        zones.setBits(zoneIndex,4,0,16,w);
    }
    private void remapDigitalRefs(int recordIndex,int removedRef)throws Exception{
        int[] offsets={68,70};for(int off:offsets){int v=digital.getBits(recordIndex,off,0,16);if(v==removedRef)digital.setBits(recordIndex,off,0,16,65535);else if(v!=65535&&v>removedRef)digital.setBits(recordIndex,off,0,16,v-1);}
    }
    private void remapScanListRefs(int removedRef)throws Exception{
        for(int i=0;i<scanLists.count();i++){int count=scanLists.getBits(i,4,0,16);for(int j=0;j<count;j++){int off=16+j*4;int ref=scanLists.getBits(i,off,0,16);if(ref==removedRef)scanLists.setBits(i,off,0,16,65535);else if(ref!=65535&&ref>removedRef)scanLists.setBits(i,off,0,16,ref-1);}}
    }

    public synchronized boolean isLoaded(){return loaded&&digital!=null&&analog!=null&&zones!=null;}
    public synchronized File dmrDir(){return dmr;}
    public synchronized long loadedAt(){return loadedAt;}
    public synchronized RcdbFile digitalTable() throws Exception {ensureLoaded();return digital;}
    public synchronized RcdbFile analogTable() throws Exception {ensureLoaded();return analog;}
    public synchronized int zoneCount() throws Exception {ensureLoaded();return zones.count();}
    public synchronized String zoneAlias(int zoneIndex){
        try{return zoneIndex>=0&&zoneIndex<zoneAliases.count()?zoneAliases.alias(zoneIndex):"区域 "+(zoneIndex+1);}catch(Throwable t){return "区域 "+(zoneIndex+1);}
    }
    public synchronized List<Member> zoneMembers(int zoneIndex) throws Exception {
        ensureLoaded();
        int count=zones.getBits(zoneIndex,4,0,16);
        List<Member> out=new ArrayList<>();
        for(int i=0;i<count;i++){
            int off=ZONE_DATA_OFFSET+i*4;
            int ref=zones.getBits(zoneIndex,off,0,16);
            int type=zones.getBits(zoneIndex,off+2,0,16);
            if(ref!=0)out.add(new Member(ref-1,type));
        }
        return out;
    }
    public synchronized String channelAlias(int type,int index) throws Exception {
        return type==1?analog.alias(index):digital.alias(index);
    }
    public synchronized void saveDigitalChannel(int index) throws Exception {
        digital.write(new File(dmr,"DMR_C_DChannel")); markDirty("D:"+index);
    }
    public synchronized void saveAnalogChannel(int index) throws Exception {
        analog.write(new File(dmr,"DMR_C_AChannel")); markDirty("A:"+index);
    }
    public synchronized void saveAllTables() throws Exception {
        ensureLoaded();
        digital.write(new File(dmr,"DMR_C_DChannel"));
        analog.write(new File(dmr,"DMR_C_AChannel"));
        zones.write(new File(dmr,"DMR_C_Zone"));
        zoneAliases.write(new File(dmr,"DMR_C_ZoneAlias"));
    }
    public synchronized boolean isDirty(){return !edits.isEmpty();}
    public synchronized int editCount(){return edits.size();}
    public synchronized boolean isChannelDirty(int type,int index){return edits.contains((type==1?"A:":"D:")+index);}
    public synchronized void markClean(){edits.clear();}
    private void markDirty(String key){edits.add(key);}
    private void ensureLoaded(){if(!isLoaded())throw new IllegalStateException("RCDB 尚未读取");}

    private static RcdbFile readRequired(File dir,String[] names,int recordSize) throws Exception {
        for(String name:names){File f=new File(dir,name);if(f.isFile())return RcdbFile.read(f,recordSize);}
        throw new Exception("工作区缺少 RCDB 表: "+names[0]);
    }
    private static RcdbFile readOptional(File dir,String[] names,int recordSize) throws Exception {
        for(String name:names){File f=new File(dir,name);if(f.isFile())return RcdbFile.read(f,recordSize);}
        return null;
    }
    private static byte[] readRawOptional(File dir,String[] names) throws Exception {
        for(String name:names){File f=new File(dir,name);if(f.isFile())return RcdbFile.readAll(f);}
        return null;
    }
    private static int getU16(byte[] data,int offset){
        return (data[offset]&255)|((data[offset+1]&255)<<8);
    }
    private static void putU16(byte[] data,int offset,int value){
        data[offset]=(byte)value;data[offset+1]=(byte)(value>>>8);
    }
    private static void writeBytes(File file,byte[] data)throws Exception{
        FileOutputStream out=new FileOutputStream(file);
        try{out.write(data);}finally{out.close();}
    }
    private static void copyTree(File src,File dst) throws Exception {
        if(!dst.mkdirs()&&!dst.isDirectory())throw new Exception("无法创建目录: "+dst);
        File[] files=src.listFiles();if(files==null)return;
        for(File f:files){if(f.isDirectory())copyTree(f,new File(dst,f.getName()));else copyFile(f,new File(dst,f.getName()));}
    }
    private static void copyFile(File src,File dst) throws Exception {
        File p=dst.getParentFile();if(p!=null&&!p.exists()&&!p.mkdirs())throw new Exception("无法创建目录");
        FileInputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(dst);
        try{byte[] b=new byte[8192];int n;while((n=in.read(b))>=0)out.write(b,0,n);}finally{in.close();out.close();}
    }
    private static void deleteTree(File f){
        if(f==null||!f.exists())return;
        if(f.isDirectory()){File[] children=f.listFiles();if(children!=null)for(File c:children)deleteTree(c);}
        f.delete();
    }
}

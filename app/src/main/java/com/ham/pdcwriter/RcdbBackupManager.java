package com.ham.pdcwriter;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Automatic named RCDB backups, permanent original snapshot and rolling five versions. */
public final class RcdbBackupManager {
    private static final String PREFS="pdc760_writer";
    private static final String KEY_ORIGINAL="original_rcdb_backup";
    private static final String PREFIX_ORIGINAL="original-";
    private static final String PREFIX_PREWRITE="prewrite-";
    private static final String PREFIX_WRITE="write-";
    private static final String PREFIX_READ="read-";
    private static final int KEEP_RECENT=5;

    public static final class Entry {
        public final File folder;
        public final String name,type;
        public final long time;
        Entry(File folder,String name,String type,long time){this.folder=folder;this.name=name;this.type=type;this.time=time;}
        public String label(){
            String stamp=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.CHINA).format(new Date(time));
            return type+"  ·  "+stamp+"\n"+name;
        }
    }

    private RcdbBackupManager(){}
    public static File baseDir(Context c){File ext=c.getExternalFilesDir(null);return new File(ext!=null?ext:c.getFilesDir(),"ARCH_PDC760_WRITER/backups");}
    public static synchronized File ensureOriginal(Context context,File sourceDmr) throws Exception {
        SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        String old=p.getString(KEY_ORIGINAL,""); File existed=old.isEmpty()?null:new File(old);
        if(existed!=null&&new File(existed,"DMR/DMR_C_DChannel").isFile())return existed;
        File dest=new File(baseDir(context),PREFIX_ORIGINAL+stamp()); copyTree(sourceDmr,new File(dest,"DMR"));
        p.edit().putString(KEY_ORIGINAL,dest.getAbsolutePath()).apply(); trim(context); return dest;
    }
    public static synchronized File archiveWorkspace(Context context,File workspaceDmr,String prefix) throws Exception {
        File dest=new File(baseDir(context),prefix+stamp()); copyTree(workspaceDmr,new File(dest,"DMR")); trim(context); return dest;
    }
    public static synchronized List<Entry> list(Context context){
        List<Entry> out=new ArrayList<>(); File[] dirs=baseDir(context).listFiles();
        if(dirs!=null)for(File d:dirs){
            if(!d.isDirectory()||!new File(d,"DMR/DMR_C_DChannel").isFile()||!new File(d,"DMR/DMR_C_AChannel").isFile())continue;
            String n=d.getName(),type=null;
            if(n.startsWith(PREFIX_ORIGINAL))type="原始 RCDB"; else if(n.startsWith(PREFIX_PREWRITE))type="写入前备份"; else if(n.startsWith(PREFIX_WRITE))type="写入完成版本";
            if(type!=null)out.add(new Entry(d,n,type,d.lastModified()));
        }
        Collections.sort(out,new Comparator<Entry>(){public int compare(Entry a,Entry b){return Long.compare(b.time,a.time);}}); return out;
    }
    public static synchronized void trim(Context context){
        List<Entry> all=list(context); List<Entry> recent=new ArrayList<>();
        for(Entry e:all)if(!"原始 RCDB".equals(e.type))recent.add(e);
        for(int i=KEEP_RECENT;i<recent.size();i++)deleteTree(recent.get(i).folder);
    }
    public static synchronized void cleanupReadTemp(File folder){
        File parent=folder==null?null:folder.getParentFile();
        if(parent!=null){File[] dirs=parent.listFiles();if(dirs!=null)for(File d:dirs)if(d.isDirectory()&&d.getName().startsWith(PREFIX_READ))deleteTree(d);}
        else if(folder!=null)deleteTree(folder);
    }
    private static String stamp(){return new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date());}
    private static void copyTree(File src,File dst) throws Exception {
        if(!dst.mkdirs()&&!dst.isDirectory())throw new Exception("无法创建备份目录");
        File[] fs=src.listFiles();if(fs==null)throw new Exception("备份源为空");
        for(File f:fs){if(f.isDirectory())copyTree(f,new File(dst,f.getName()));else copyFile(f,new File(dst,f.getName()));}
    }
    private static void copyFile(File src,File dst) throws Exception {
        File p=dst.getParentFile();if(p!=null&&!p.exists()&&!p.mkdirs())throw new Exception("无法创建目录");
        FileInputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(dst);
        try{byte[] b=new byte[8192];int n;while((n=in.read(b))>=0)out.write(b,0,n);}finally{in.close();out.close();}
    }
    private static void deleteTree(File f){if(f==null||!f.exists())return;if(f.isDirectory()){File[] c=f.listFiles();if(c!=null)for(File x:c)deleteTree(x);}f.delete();}
}

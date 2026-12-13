package com.ham.pdcwriter;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads list names directly from the device's world-readable /rcdb files. */
public final class RcdbNameStore {
    private static final String DIR = "/rcdb/DMR/";
    private static String fallbackDir;
    private static String primaryDir;
    private RcdbNameStore() { }

    public static List<String> scanNames(){ return names(DIR+"DMR_C_ScanConfig",52); }
    public static List<String> roamNames(){ return names(DIR+"DMR_C_RoamConfig",40); }
    public static List<String> priorScanNames(){ return names(DIR+"DMR_C_PriorDigitalCHScanConfig",40); }
    public static List<String> emergencyNames(){ return names(DIR+"DMR_C_DEmergency",48); }

    public static void setFallbackDir(String dir){ fallbackDir=dir; }
    public static void setPrimaryDir(String dir){ primaryDir=dir; }
    public static List<String> names(String path,int recordSize){
        ArrayList<String> out=new ArrayList<>();
        try{
            File source=primaryDir==null?new File(path):new File(primaryDir,new File(path).getName());
            byte[] b=read(source);
            if(b.length<46)return out;
            int count=(b[42]&255)|((b[43]&255)<<8);
            int start=b.length-count*recordSize;
            if(start<38)return out;
            for(int i=0;i<count;i++){
                int off=start+i*recordSize;
                int n=0;
                while(n+1<32&&off+n+1<b.length&&!(b[off+n]==0&&b[off+n+1]==0))n+=2;
                String name=ChineseText.decodeAlias(b,off,32).trim();
                if(name.length()>0)out.add(name);
            }
}catch(Throwable ignored){}
        if(out.isEmpty()&&fallbackDir!=null){
            try{
                byte[] b=read(new File(fallbackDir,new File(path).getName()));
                if(b.length>=46){
                    int count=(b[42]&255)|((b[43]&255)<<8); int start=b.length-count*recordSize;
                    if(start>=38)for(int i=0;i<count;i++){int off=start+i*recordSize;int n=0;while(n+1<32&&off+n+1<b.length&&!(b[off+n]==0&&b[off+n+1]==0))n+=2;String name=ChineseText.decodeAlias(b,off,32).trim();if(name.length()>0)out.add(name);}
                }
            }catch(Throwable ignored){}
        }
        return out;
    }

    private static byte[] read(File f) throws Exception {
        FileInputStream in=new FileInputStream(f);
        try{
            byte[] out=new byte[(int)f.length()];
            int p=0,n;
            while(p<out.length&&(n=in.read(out,p,out.length-p))>0)p+=n;
            return out;
        }finally{in.close();}
    }
}




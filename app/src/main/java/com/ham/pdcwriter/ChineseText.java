package com.ham.pdcwriter;

import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Normalizes firmware Chinese text to Simplified Chinese and repairs common mojibake. */
public final class ChineseText {
    private static final Charset GB18030 = Charset.forName("GB18030");
    private static final Charset BIG5 = Charset.forName("Big5");
    private static final Map<Character,Character> FALLBACK = new HashMap<>();
    private static Object transliterator;
    private static Method transform;

    static {
        String s="臺灣湾體国語号碼频組联網絡線終端設備對講機車載電話麥克風揚聲器聽筒開關啟動閉鎖選擇項數據資料記憶錄區應急警報按鍵側頂屏幕顯示讀寫入檢查錯誤恢復備份轉換確認刪除狀態靜噪音壓擴縮擾間隔發射接收功率標準自動手動廣東話連接失敗成功安裝升級版本說明";
        String t="台湾湾体国语号码频组联网络线终端设备对讲机车载电话麦克风扬声器听筒开关启动闭锁选择项数据资料记忆录区应急警报按键侧顶屏幕显示读写入检查错误恢复备份转换确认删除状态静噪音压扩缩扰间隔发射接收功率标准自动手动广东话连接失败成功安装升级版本说明";
        for(int i=0;i<Math.min(s.length(),t.length());i++) FALLBACK.put(s.charAt(i),t.charAt(i));
        try {
            Class<?> c=Class.forName("android.icu.text.Transliterator");
            Method get=c.getMethod("getInstance", String.class);
            transliterator=get.invoke(null,"Traditional-Simplified");
            transform=c.getMethod("transliterate", String.class);
        } catch(Throwable ignored){}
    }

    private ChineseText(){}

    public static String toSimplified(String s){
        if(s==null||s.length()==0)return s;
        if(transliterator!=null&&transform!=null){try{return (String)transform.invoke(transliterator,s);}catch(Throwable ignored){}}
        StringBuilder b=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){char c=s.charAt(i);Character t=FALLBACK.get(c);b.append(t==null?c:t);}
        return b.toString();
    }

    public static String toDevice(String s){ return toSimplified(s==null?"":s).trim(); }

    public static String clean(String s){
        if(s==null||s.length()==0)return "";
        String best=s; int bestScore=score(s);
        String t=tryDecode(s, StandardCharsets.ISO_8859_1, StandardCharsets.UTF_8);
        if(score(t)>bestScore){best=t;bestScore=score(t);}
        t=tryDecode(s, GB18030, StandardCharsets.UTF_8);
        if(score(t)>bestScore){best=t;bestScore=score(t);}
        t=tryDecode(s, BIG5, StandardCharsets.UTF_8);
        if(score(t)>bestScore){best=t;bestScore=score(t);}
        t=tryDecode(s, StandardCharsets.ISO_8859_1, GB18030);
        if(score(t)>bestScore){best=t;}
        return toSimplified(best);
    }

    public static String decodeAlias(byte[] data,int off,int max){
        int n=Math.min(max,data.length-off); int end=n;
        while(end>=2&&!(data[off+end-2]==0&&data[off+end-1]==0))end-=2;
        if(end<2)end=n;
        byte[] raw=java.util.Arrays.copyOfRange(data,off,off+end);
        String best=new String(raw,StandardCharsets.UTF_16LE).replace("\u0000","").trim();
        int bestScore=score(best);
        for(Charset c:new Charset[]{GB18030,BIG5}){
            String t=new String(raw,c).replace("\u0000","").trim();
            if(score(t)>bestScore){best=t;bestScore=score(t);}
        }
        return toSimplified(best);
    }

    private static String tryDecode(String s,Charset from,Charset to){
        try{
            byte[] bytes=s.getBytes(from);
            String out=new String(bytes,to);
            return out.indexOf('\uFFFD')>=0?s:out;
        }catch(Throwable t){return s;}
    }

    private static int score(String s){
        if(s==null)return -9999; int score=0;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c>='\u4E00'&&c<='\u9FFF')score+=8;
            else if((c>='0'&&c<='9')||(c>='A'&&c<='Z')||(c>='a'&&c<='z'))score+=3;
            else if(c==' '||c=='-'||c=='_'||c=='.'||c=='/'||c=='('||c==')')score+=1;
            else if(c=='\uFFFD'||c<32)score-=30;
            else if(c>=0xE000&&c<=0xF8FF)score-=20;
            else if(c>=0x80&&c<=0x24F)score-=2;
            else score-=4;
        }
        return score;
    }
}

package com.ham.pdcwriter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RcdbFile {
    public static final int DIGITAL_RECORD = 72;
    public static final int ANALOG_RECORD = 64;
    private byte[] data;
    private final int recordSize;
    private int count;
    private int recordStart;

    public RcdbFile(byte[] bytes, int recordSize) {
        if (bytes == null || bytes.length < 46 || recordSize <= 0) throw new IllegalArgumentException("RCDB 文件头不完整");
        this.data = bytes.clone();
        this.recordSize = recordSize;
        this.count = u16(data, 42);
        this.recordStart = data.length - count * recordSize;
        if (count < 0 || recordStart < 38) throw new IllegalArgumentException("RCDB 记录区异常");
    }

    public static RcdbFile read(File file, int recordSize) throws Exception {
        return new RcdbFile(readAll(file), recordSize);
    }

    public int count() { return count; }
    public int recordSize() { return recordSize; }

    public byte[] record(int index) {
        check(index);
        return Arrays.copyOfRange(data, recordStart + index * recordSize, recordStart + (index + 1) * recordSize);
    }
    public void appendRecord(byte[] record) {
        if(record==null||record.length!=recordSize)throw new IllegalArgumentException("记录长度错误");
        byte[] next=new byte[data.length+recordSize];
        System.arraycopy(data,0,next,0,data.length);
        System.arraycopy(record,0,next,data.length,recordSize);
        data=next; count++; recordStart=data.length-count*recordSize; updateHeader();
    }
    public void removeRecord(int index) {
        check(index); int at=recordStart+index*recordSize;
        byte[] next=new byte[data.length-recordSize];
        System.arraycopy(data,0,next,0,at);
        System.arraycopy(data,at+recordSize,next,at,data.length-at-recordSize);
        data=next; count--; recordStart=data.length-count*recordSize; updateHeader();
    }
    public int getInt(int index,int offset){return (int)u32(record(index),offset);}
    public void setInt(int index,int offset,int value){putBits(index,offset,0,32,value & 0xffffffffL);}
    private void updateHeader(){putUnsigned(data,28,32,data.length-38);putUnsigned(data,42,16,count);putUnsigned(data,44,16,count);}

    public String alias(int index) {
        return ChineseText.decodeAlias(record(index), 0, 32);
    }

    public long txHz(int index) { return u32(record(index), 40); }
    public long rxHz(int index) { return u32(record(index), 36); }
    public void setTxHz(int index,long hz){ putBits(index,40,0,32,hz); }
    public void setRxHz(int index,long hz){ putBits(index,36,0,32,hz); }
    public void setAlias(int index,String alias){
        byte[] value=alias==null?new byte[0]:alias.getBytes(StandardCharsets.UTF_16LE);
        int at=recordStart+index*recordSize;
        Arrays.fill(data,at,at+32,(byte)0);
        System.arraycopy(value,0,data,at,Math.min(32,value.length));
    }

    public int getBits(int index, int offset, int start, int length) {
        byte[] r = record(index);
        int width = Math.min(32, start + length);
        long value = getUnsigned(r, offset, width);
        long mask = length == 32 ? 0xffffffffL : ((1L << length) - 1);
        return (int) ((value >>> start) & mask);
    }

    public void setBits(int index, int offset, int start, int length, int newValue) {
        if (start < 0 || length <= 0 || start + length > 32) throw new IllegalArgumentException("位域范围错误");
        int at = recordStart + index * recordSize;
        int width = Math.min(32, start + length);
        long value = getUnsigned(data, at + offset, width);
        long mask = length == 32 ? 0xffffffffL : ((1L << length) - 1);
        value &= ~(mask << start);
        value |= ((long) newValue & mask) << start;
        putUnsigned(data, at + offset, width, value);
    }

    /** RCDB tone word: low 12 bits are value; bit15 marks DCS, bit14 marks TX CTCSS / DCS invert. */
    public int toneType(int index, boolean rx) {
        int raw=getBits(index,rx?44:46,0,16);
        if((raw&0x0fff)==0)return 0;
        boolean dcs=(raw&0x8000)!=0;
        return dcs?(((raw&0x4000)!=0)?2:1):0;
    }
    public int toneValue(int index, boolean rx) { return getBits(index, rx ? 44 : 46, 0, 12); }
    public void setTone(int index, boolean rx, int type, int value) {
        if (type < 0 || type > 2) throw new IllegalArgumentException("亚音类型错误");
        if (value < 0 || value > 4095) throw new IllegalArgumentException("亚音值应为 0-4095");
        int flags = type==0 ? ((value==0)?0:(rx?0x0000:0x4000)) : type==1 ? 0x8000 : 0xc000;
        putBits(index,rx?44:46,0,16,flags|value);
    }
    private void putBits(int index,int offset,int start,int length,long newValue){
        int at=recordStart+index*recordSize;
        int width=Math.min(32,start+length);
        long value=getUnsigned(data,at+offset,width);
        long mask=length==32?0xffffffffL:((1L<<length)-1);
        value&=~(mask<<start); value|=((newValue&mask)<<start);
        putUnsigned(data,at+offset,width,value);
    }
    public void write(File file) throws Exception {
        RcdbChecksum.refresh(data);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) throw new Exception("无法创建目录");
        FileOutputStream out = new FileOutputStream(file);
        try { out.write(data); } finally { out.close(); }
    }

    public byte[] bytes() { return data.clone(); }

    public static String toneName(int type, int value) {
        if (type == 0) return value == 0 ? "无" : String.format(java.util.Locale.US, "CTCSS %.1f Hz", value / 10.0d);
        if (type == 1) return "DCS-N " + value;
        if (type == 2) return "DCS-I " + value;
        return "未知 " + type + ":" + value;
    }

    public static byte[] readAll(File file) throws Exception {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) >= 0) out.write(b, 0, n);
            return out.toByteArray();
        } finally { in.close(); }
    }

    public static void copyTree(File src, File dst) throws Exception {
        if (!src.isDirectory()) throw new Exception("备份目录不存在");
        if (dst.exists()) deleteTree(dst);
        if (!dst.mkdirs()) throw new Exception("无法创建写入目录");
        File[] files = src.listFiles();
        if (files == null) throw new Exception("备份目录为空");
        for (File f : files) {
            if (f.isFile()) copyFile(f, new File(dst, f.getName()));
        }
    }

    public static void copyFile(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        try {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) >= 0) out.write(b, 0, n);
        } finally { in.close(); out.close(); }
    }

    public static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteTree(c);
        }
        f.delete();
    }

    private void check(int i) { if (i < 0 || i >= count) throw new IllegalArgumentException("信道索引越界"); }
    private static int u16(byte[] b, int o) { return (b[o] & 255) | ((b[o + 1] & 255) << 8); }
    private static long u32(byte[] b, int o) { return (u16(b, o) & 0xffffL) | ((long) u16(b, o + 2) << 16); }
    private static long getUnsigned(byte[] b, int o, int width) {
        if (width <= 8) return b[o] & 255L;
        if (width <= 16) return u16(b, o);
        return u32(b, o);
    }
    private static void putUnsigned(byte[] b, int o, int width, long value) {
        if (width <= 8) { b[o] = (byte) value; return; }
        if (width <= 16) { b[o] = (byte) value; b[o + 1] = (byte) (value >>> 8); return; }
        for (int i = 0; i < 4; i++) b[o + i] = (byte) (value >>> (8 * i));
    }
}








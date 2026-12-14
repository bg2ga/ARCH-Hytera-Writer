package com.ham.pdcwriter;

import java.util.Arrays;
import java.util.zip.CRC32;

/** Helpers for RCDB block-structured files such as Comm_Hardware and Comm_UI. */
final class RcdbBlocks {
    private static final int BLOCK_HEADER = 26;
    private static final int DIRECTORY = 32;
    private static final int ENTRY_SIZE = 6;

    private RcdbBlocks() { }

    static int blockOffset(byte[] table, int blockId) {
        if (table == null || table.length < DIRECTORY) throw new IllegalArgumentException("块目录不完整");
        int count = u16(table, 4);
        if (count > (table.length - DIRECTORY) / ENTRY_SIZE) throw new IllegalArgumentException("块目录数量异常");
        int dataBase = DIRECTORY + count * ENTRY_SIZE;
        for (int i = 0; i < count; i++) {
            int entry = DIRECTORY + i * ENTRY_SIZE;
            if (u16(table, entry) == blockId) {
                long offset = (long) dataBase + u32(table, entry + 2);
                if (offset < dataBase || offset + BLOCK_HEADER > table.length) throw new IllegalArgumentException("块偏移异常: " + blockId);
                return (int) offset;
            }
        }
        throw new IllegalArgumentException("缺少配置块: " + blockId);
    }

    static int blockSize(byte[] table, int blockId) {
        int offset = blockOffset(table, blockId);
        int count = u16(table, 4);
        int dataBase = DIRECTORY + count * ENTRY_SIZE;
        int next = table.length;
        for (int i = 0; i < count; i++) {
            long candidate = (long) dataBase + u32(table, DIRECTORY + i * ENTRY_SIZE + 2);
            if (candidate > offset && candidate < next) next = (int) candidate;
        }
        int size = next - offset - BLOCK_HEADER;
        if (size < 0) throw new IllegalArgumentException("块尺寸异常: " + blockId);
        return size;
    }

    static byte[] blockData(byte[] table, int blockId) {
        int offset = blockOffset(table, blockId) + BLOCK_HEADER;
        return Arrays.copyOfRange(table, offset, offset + blockSize(table, blockId));
    }

    static void putBlockData(byte[] table, int blockId, byte[] data) {
        int size = blockSize(table, blockId);
        if (data == null || data.length != size) throw new IllegalArgumentException("块数据尺寸应为 " + size);
        System.arraycopy(data, 0, table, blockOffset(table, blockId) + BLOCK_HEADER, size);
    }

    /** RCDB block files store the CRC-32 of bytes 20..end as a little-endian 64-bit value at offset 12. */
    static void finish(byte[] table) {
        if (table == null || table.length < 20) throw new IllegalArgumentException("配置表头不完整");
        Arrays.fill(table, 16, 20, (byte) 0);
        CRC32 crc = new CRC32();
        crc.update(table, 20, table.length - 20);
        put32(table, 12, (int) crc.getValue());
    }

    private static void put32(byte[] data, int offset, int value) {
        data[offset] = (byte) value;
        data[offset + 1] = (byte) (value >>> 8);
        data[offset + 2] = (byte) (value >>> 16);
        data[offset + 3] = (byte) (value >>> 24);
    }

    private static int u16(byte[] data, int offset) {
        return (data[offset] & 255) | ((data[offset + 1] & 255) << 8);
    }

    private static long u32(byte[] data, int offset) {
        return (u16(data, offset) & 0xffffL) | ((long) u16(data, offset + 2) << 16);
    }
}

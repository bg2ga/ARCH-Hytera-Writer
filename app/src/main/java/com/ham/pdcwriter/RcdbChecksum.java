package com.ham.pdcwriter;

import android.util.Base64;

public final class RcdbChecksum {
    private static final String TABLE_B64 =
        "AMGBQAHAgEEBwIBBAMGBQAHAgEEAwYFAAMGBQAHAgEEBwIBBAMGBQADBgUABwIBBAMGBQAHAgEEBwIBBAMGBQAHAgEEAwYFAAMGBQAHAgEEAwYFAAcCAQQHAgEEAwYFAAMGBQAHAgEEBwIBBAMGBQAHAgEEAwYFAAMGBQAHAgEEBwIBBAMGBQADBgUABwIBBAMGBQAHAgEEBwIBBAMGBQADBgUABwIBBAcCAQQDBgUABwIBBAMGBQADBgUABwIBBAMGBQAHAgEEBwIBBAMGBQAHAgEEAwYFAAMGBQAHAgEEBwIBBAMGBQADBgUABwIBBAMGBQAHAgEEBwIBBAMGBQADAwQHDAwLCxgYHxwXFxATMDA3ND8/ODgrKywvJCQjI2BgZ2Rvb2hoe3t8f3R0c3BTU1RXXFxbW0hIT0xHR0BDwMDHxM/PyMjb29zf1NTT0PPz9Pf8/Pv76Ojv7Ofn4OCjo6SnrKyrq7i4v7y3t7CzkJCXlJ+fmJiLi4yPhISDgoGBhoWOjomJmpqdnpWVkpGysrW2vb26uqmprq2mpqGh4uLl5u3t6ur5+f799vbx8tHR1tXe3tnZysrNzsXFwsFCQkVGTU1KSllZXl1WVlFScXF2dX5+eXlqam1uZWViYiEhJiUuLikpOjo9PjU1MjESEhUWHR0aGgkJDg0GBgEA=";
    private static final byte[] TABLES = Base64.decode(TABLE_B64, Base64.DEFAULT);

    private RcdbChecksum() { }

    public static void refresh(byte[] file) {
        file[12] = 0; file[13] = 0; file[14] = 0; file[15] = 0;
        file[16] = 0; file[17] = 0; file[18] = 0; file[19] = 0;
        int crc = crc16(file);
        file[18] = (byte) crc;
        file[19] = (byte) (crc >>> 8);
    }

    public static int crc16(byte[] data) {
        int highState = 0xff;
        int indexState = 0xff;
        int lowState = 0;
        for (byte value : data) {
            indexState ^= value & 0xff;
            int highTable = TABLES[indexState] & 0xff;
            lowState = TABLES[256 + indexState] & 0xff;
            highState ^= highTable;
            indexState = highState & 0xff;
            highState = lowState;
        }
        return ((indexState << 8) | lowState) & 0xffff;
    }
}



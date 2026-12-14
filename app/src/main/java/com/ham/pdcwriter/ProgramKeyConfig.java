package com.ham.pdcwriter;

import java.util.Arrays;

/** PDC760/PDC680 programmable-key definitions shared by Comm_Hardware block 50 and Comm_UI block 591. */
final class ProgramKeyConfig {
    static final int HARDWARE_BLOCK = 50;
    static final int UI_BLOCK = 591;
    static final int HARDWARE_BLOCK_SIZE = 40;
    static final int UI_BLOCK_SIZE = 4;

    static final int LONG_PRESS_OFFSET = 34;
    static final int SK1_LONG_PRESS_OFFSET = 36;
    static final int DEFAULT_LONG_PRESS = 2000;
    static final int DEFAULT_SK1_LONG_PRESS = 500;

    /** Stable values used by the PDC760/PDC680 DMR RCDB Programming Key table. */
    static final String[] FUNCTIONS = {
        "无", "静噪打开", "相机", "监听", "噪声信道删除", "手动执行扫描", "越区切换", "录像",
        "切换音频通道", "背景扫描", "区域/组群上调", "区域/组群下调", "紧急报警开启", "紧急报警关闭",
        "切换工作模式", "扰频/加密", "调整功率级别", "控制中心", "截屏", "倒放", "单独工作", "脱网",
        "隐蔽模式", "顶屏反转", "调整静噪级别", "位置上报", "窄带漫游", "扫描", "语音播报", "回望扫描",
        "仅接收空口加密业务", "一键呼叫 1", "一键呼叫 2", "一键呼叫 3", "一键呼叫 4", "一键呼叫 5",
        "优先打断", "模式自动切换", "开始执法录像", "结束执法录像", "拆线", "执法拍照", "执法录音",
        "自定义", "一键打开应用程序", "POC优先使用按键", "查看邻站列表", "切换控制信道",
        "进入区域/组群列表", "预设信道1", "预设信道2", "预设信道3", "预设信道4", "切换蓝牙设备",
        "屏幕录制", "语音登记", "守候组切换", "窄带网络", "一键静音", "屏幕锁", "视频呼叫"
    };

    static final String[] GROUP_TITLES = {
        "SK2 可编程键", "SK3 可编程键", "P1 可编程键", "P2 可编程键", "P3 可编程键", "TK 顶键"
    };

    static final String[] GROUP_HINTS = {
        "常用侧键，支持短按 / 长按 / 双击", "常用侧键，支持短按 / 长按 / 双击",
        "部分机型或配件支持，未配备请保持“无”", "部分机型或配件支持，未配备请保持“无”",
        "部分机型或配件支持，未配备请保持“无”", "顶部 TK / 紧急报警键，支持短按 / 长按"
    };

    static final String[] BINDING_LABELS = {
        "短按", "长按", "双击", "短按", "长按", "双击", "短按", "长按", "双击",
        "短按", "长按", "双击", "短按", "长按", "双击", "短按", "长按"
    };

    static final int[] BINDING_OFFSETS = {0,2,4,6,8,10,12,14,16,18,20,22,24,26,28,30,32};
    static final int[] GROUP_START = {0,3,6,9,12,15};
    static final int[] GROUP_COUNT = {3,3,3,3,3,2};

    /** Defaults from the MDM DMR Programming Key template. */
    static final int[] DEFAULT_FUNCTIONS = {1,16,21,0,0,20,0,0,0,0,0,0,0,0,0,4,5};

    static final String[] LOCK_LABELS = {
        "音量旋钮同步锁定", "信道/组旋钮同步锁定", "SK2 键同步锁定", "SK3 键同步锁定", "PTT 键同步锁定",
        "TK / 紧急报警键同步锁定", "P1 键同步锁定", "P2 键同步锁定", "P3 键同步锁定"
    };
    static final boolean[] DEFAULT_LOCKS = {false, true, false, false, false, false, false, false, false};

    static final class Snapshot {
        final int[] functions;
        final int longPressDuration;
        final int sk1LongPressDuration;
        final boolean[] locks;

        Snapshot(int[] functions, int longPressDuration, int sk1LongPressDuration, boolean[] locks) {
            this.functions = functions;
            this.longPressDuration = longPressDuration;
            this.sk1LongPressDuration = sk1LongPressDuration;
            this.locks = locks;
        }
    }

    private ProgramKeyConfig() { }

    static Snapshot read(byte[] hardwareBlock, byte[] uiBlock) {
        if (hardwareBlock == null || hardwareBlock.length < HARDWARE_BLOCK_SIZE) throw new IllegalArgumentException("Comm_Hardware 按键块不完整");
        if (uiBlock == null || uiBlock.length < UI_BLOCK_SIZE) throw new IllegalArgumentException("Comm_UI 锁键块不完整");
        int[] values = new int[BINDING_OFFSETS.length];
        for (int i = 0; i < values.length; i++) values[i] = u16(hardwareBlock, BINDING_OFFSETS[i]);
        boolean[] locks = new boolean[LOCK_LABELS.length];
        int lockBits = u16(uiBlock, 0);
        for (int i = 0; i < locks.length; i++) locks[i] = (lockBits & (1 << i)) != 0;
        return new Snapshot(values, u16(hardwareBlock, LONG_PRESS_OFFSET), u16(hardwareBlock, SK1_LONG_PRESS_OFFSET), locks);
    }

    static void write(byte[] hardwareBlock, byte[] uiBlock, int[] values, int longPressDuration, int sk1LongPressDuration, boolean[] locks) {
        if (hardwareBlock == null || hardwareBlock.length < HARDWARE_BLOCK_SIZE) throw new IllegalArgumentException("Comm_Hardware 按键块不完整");
        if (uiBlock == null || uiBlock.length < UI_BLOCK_SIZE) throw new IllegalArgumentException("Comm_UI 锁键块不完整");
        if (values == null || values.length != BINDING_OFFSETS.length) throw new IllegalArgumentException("按键配置数量错误");
        if (locks == null || locks.length != LOCK_LABELS.length) throw new IllegalArgumentException("同步锁定配置数量错误");
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0 || values[i] > 65535) throw new IllegalArgumentException(BINDING_LABELS[i] + " 超出范围");
            putU16(hardwareBlock, BINDING_OFFSETS[i], values[i]);
        }
        if (longPressDuration < 100 || longPressDuration > 10000) throw new IllegalArgumentException("长按时间应在 100–10000 毫秒之间");
        if (sk1LongPressDuration < 100 || sk1LongPressDuration > 10000) throw new IllegalArgumentException("SK1 长按时间应在 100–10000 毫秒之间");
        putU16(hardwareBlock, LONG_PRESS_OFFSET, longPressDuration);
        putU16(hardwareBlock, SK1_LONG_PRESS_OFFSET, sk1LongPressDuration);
        int lockBits = u16(uiBlock, 0) & ~0x01ff;
        for (int i = 0; i < locks.length; i++) if (locks[i]) lockBits |= 1 << i;
        putU16(uiBlock, 0, lockBits);
    }

    static String functionName(int value) {
        return value >= 0 && value < FUNCTIONS.length ? FUNCTIONS[value] : "保留值 (" + value + ")";
    }

    static String[] optionsFor(int current) {
        if (current >= 0 && current < FUNCTIONS.length) return Arrays.copyOf(FUNCTIONS, FUNCTIONS.length);
        String[] options = Arrays.copyOf(FUNCTIONS, FUNCTIONS.length + 1);
        options[FUNCTIONS.length] = "保留原值 (" + current + ")";
        return options;
    }

    static int selectedFunction(int current, int selectedIndex) {
        if (current < 0 || current >= FUNCTIONS.length) {
            return selectedIndex == FUNCTIONS.length ? current : selectedIndex;
        }
        return selectedIndex;
    }

    private static int u16(byte[] data, int offset) {
        return (data[offset] & 255) | ((data[offset + 1] & 255) << 8);
    }

    private static void putU16(byte[] data, int offset, int value) {
        data[offset] = (byte) value;
        data[offset + 1] = (byte) (value >>> 8);
    }
}

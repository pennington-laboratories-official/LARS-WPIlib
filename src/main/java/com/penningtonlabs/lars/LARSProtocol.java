package com.penningtonlabs.lars;

final class LARSProtocol {
    static final int API_COMMAND = 0x100;
    static final int API_STATUS = 0x101;
    static final int API_MEASUREMENT = 0x102;
    static final int API_LIMIT = 0x103;
    static final int API_OBJECT_META = 0x120;
    static final int API_OBJECT_POSITION_BASE = 0x130;
    static final int API_TRACK_META_BASE = 0x138;
    static final int API_TRACK_VELOCITY_BASE = 0x140;
    static final int API_GRID_FRAGMENT_BASE = 0x150;

    static final int CMD_REQUEST_MEASUREMENT = 0x01;
    static final int CMD_SET_MODE = 0x02;
    static final int CMD_REQUEST_LIMIT = 0x03;
    static final int CMD_REQUEST_STATUS = 0x04;
    static final int CMD_SET_BROADCAST = 0x05;
    static final int CMD_SET_BROADCAST_RATE = 0x06;
    static final int CMD_SET_COORDINATE_FORMAT = 0x07;
    static final int CMD_SET_MAX_OBJECTS = 0x08;
    static final int CMD_SET_SHARPENER = 0x09;
    static final int CMD_SET_TRANSFORM_PART_0 = 0x0A;
    static final int CMD_SET_TRANSFORM_PART_1 = 0x0B;
    static final int CMD_ENABLE_TRANSFORM = 0x0C;
    static final int CMD_SET_COORDINATE_FRAME = 0x0D;
    static final int CMD_SET_DEVICE_ID = 0x0E;
    static final int CMD_SAVE_CONFIGURATION = 0x0F;

    private LARSProtocol() {}

    static int u8(byte value) {
        return value & 0xFF;
    }

    /** True when an 8-bit sequence is newer under modulo-256 ordering. */
    static boolean isNewerSequence(int incoming, int current) {
        if (current < 0) return true;
        int delta = (incoming - current) & 0xFF;
        return delta != 0 && delta < 128;
    }

    static int u16(byte low, byte high) {
        return u8(low) | (u8(high) << 8);
    }

    static short i16(byte low, byte high) {
        return (short) u16(low, high);
    }

    static byte[] command(int opcode, int sequence, int... args) {
        byte[] data = new byte[8];
        data[0] = (byte) opcode;
        data[1] = (byte) sequence;
        for (int i = 0; i < args.length && i < 6; i++) {
            data[i + 2] = (byte) args[i];
        }
        return data;
    }

    static void putI16(byte[] target, int offset, int value) {
        target[offset] = (byte) (value & 0xFF);
        target[offset + 1] = (byte) ((value >>> 8) & 0xFF);
    }
}

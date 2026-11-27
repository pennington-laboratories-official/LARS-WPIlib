package com.penningtonlabs.lars;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LARSProtocolTest {
    @Test
    void defaultCanIdentityMatchesFirmware() {
        assertEquals(21, LARS.DEFAULT_MANUFACTURER_ID);
        assertEquals(6, LARS.DEFAULT_DEVICE_TYPE);
    }

    @Test
    void commandFrameUsesLittleEndianArguments() {
        byte[] frame = LARSProtocol.command(0x02, 0xA5, 3);
        assertEquals(0x02, LARSProtocol.u8(frame[0]));
        assertEquals(0xA5, LARSProtocol.u8(frame[1]));
        assertEquals(3, LARSProtocol.u8(frame[2]));
        assertArrayEquals(new byte[5], new byte[] {
            frame[3], frame[4], frame[5], frame[6], frame[7]
        });
    }

    @Test
    void deviceIdAndSaveCommandsUseTheCoordinatedOpcodes() {
        byte[] assign = LARSProtocol.command(LARSProtocol.CMD_SET_DEVICE_ID, 7, 42);
        byte[] save = LARSProtocol.command(LARSProtocol.CMD_SAVE_CONFIGURATION, 8);
        assertEquals(0x0E, LARSProtocol.u8(assign[0]));
        assertEquals(42, LARSProtocol.u8(assign[2]));
        assertEquals(0x0F, LARSProtocol.u8(save[0]));
    }

    @Test
    void coordinateFrameRejectsUnknownWireValues() {
        assertEquals(LARS.CoordinateFrame.SENSOR_RELATIVE, LARS.CoordinateFrame.fromWire(0));
        assertEquals(LARS.CoordinateFrame.ROBOT_RELATIVE, LARS.CoordinateFrame.fromWire(1));
        assertEquals(null, LARS.CoordinateFrame.fromWire(2));
    }

    @Test
    void protocolUsesDedicatedApiIdsForEveryGridAndObjectSlot() {
        assertEquals(0x130, LARSProtocol.API_OBJECT_POSITION_BASE);
        assertEquals(0x138, LARSProtocol.API_TRACK_META_BASE);
        assertEquals(0x140, LARSProtocol.API_TRACK_VELOCITY_BASE);
        assertEquals(0x150, LARSProtocol.API_GRID_FRAGMENT_BASE);
        assertEquals(0x157, LARSProtocol.API_GRID_FRAGMENT_BASE + 7);
        assertEquals(0x165, LARSProtocol.API_GRID_FRAGMENT_BASE + 21);
    }

    @Test
    void gridSequenceOrderingHandlesWrapAndRejectsStaleFragments() {
        assertEquals(true, LARSProtocol.isNewerSequence(0, 255));
        assertEquals(true, LARSProtocol.isNewerSequence(11, 10));
        assertEquals(false, LARSProtocol.isNewerSequence(9, 10));
        assertEquals(false, LARSProtocol.isNewerSequence(10, 10));
    }

    @Test
    void trackedObjectExposesIdentityAgeConfidenceAndVelocity() {
        LARSObject object = new LARSObject(2, 17, 9, 0, 84,
                true, LARS.CoordinateFormat.CARTESIAN, LARS.CoordinateFrame.ROBOT_RELATIVE,
                1000, 250, 3000, 120, -30, 0);
        assertEquals(2, object.getIndex());
        assertEquals(17, object.getTrackId());
        assertEquals(9, object.getAgeFrames());
        assertEquals(84, object.getConfidencePercent());
        assertEquals(true, object.isPredicted());
        assertEquals(1000.0, object.getXMillimeters());
        assertEquals(120.0, object.getVelocityXMillimetersPerSecond());
        assertEquals(-30.0, object.getVelocityYMillimetersPerSecond());
        assertEquals(LARS.CoordinateFrame.ROBOT_RELATIVE, object.getCoordinateFrame());
    }

    @Test
    void signedAndUnsigned16BitValuesDecodeCorrectly() {
        assertEquals(0x1234, LARSProtocol.u16((byte) 0x34, (byte) 0x12));
        assertEquals(-100, LARSProtocol.i16((byte) 0x9C, (byte) 0xFF));
    }

    @Test
    void signed16BitValuesEncodeLittleEndian() {
        byte[] frame = new byte[8];
        LARSProtocol.putI16(frame, 2, -100);
        assertEquals(0x9C, LARSProtocol.u8(frame[2]));
        assertEquals(0xFF, LARSProtocol.u8(frame[3]));
    }
}

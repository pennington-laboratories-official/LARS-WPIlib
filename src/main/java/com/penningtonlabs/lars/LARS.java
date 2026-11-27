package com.penningtonlabs.lars;

import edu.wpi.first.hal.CANData;
import edu.wpi.first.wpilibj.CAN;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * User-facing interface for a Pennington Laboratories LARS sensor.
 *
 * <p>Call {@link #periodic()} regularly from robotPeriodic() to process incoming frames.
 * Polling is the default; call request methods when a new response is needed.
 *
 * <p>This implementation targets WPILib 2026.2.2 and the CAN protocol in
 * docs/CAN-PROTOCOL.md. It has not yet been validated against LARS hardware.
 */
public final class LARS implements AutoCloseable {
    public enum Mode {
        FORWARD_SCAN(0),
        LIMIT_SWITCH(1),
        GRID_4X4(2),
        GRID_8X8(3),
        OBJECT_DETECTION(4);

        private final int wireValue;
        Mode(int wireValue) { this.wireValue = wireValue; }
        int wireValue() { return wireValue; }

        static Mode fromWire(int value) {
            for (Mode mode : values()) {
                if (mode.wireValue == value) return mode;
            }
            return null;
        }
    }

    public enum CoordinateFrame {
        SENSOR_RELATIVE(0),
        ROBOT_RELATIVE(1);

        private final int wireValue;
        CoordinateFrame(int wireValue) { this.wireValue = wireValue; }
        int wireValue() { return wireValue; }

        static CoordinateFrame fromWire(int value) {
            return value == 0 ? SENSOR_RELATIVE : value == 1 ? ROBOT_RELATIVE : null;
        }
    }

    public enum CoordinateFormat {
        SPHERICAL(0),
        CARTESIAN(1);

        private final int wireValue;
        CoordinateFormat(int wireValue) { this.wireValue = wireValue; }
        int wireValue() { return wireValue; }

        static CoordinateFormat fromWire(int value) {
            return value == 0 ? SPHERICAL : value == 1 ? CARTESIAN : null;
        }
    }

    /** FRC CAN manufacturer identity assigned to Pennington Laboratories. */
    public static final int DEFAULT_MANUFACTURER_ID = 21;
    /** FRC CAN device type used by LARS. */
    public static final int DEFAULT_DEVICE_TYPE = 6;

    private static final long CONNECTION_TIMEOUT_NANOS = 250_000_000L;
    private static final int INVALID_DISTANCE = 0xFFFF;

    private CAN can;
    private CAN previousCan;
    private long deviceIdChangeStartedNanos;
    private final int manufacturerId;
    private final int deviceType;
    private int deviceId;
    private final CANData rx = new CANData();
    private int nextSequence = 0;

    private volatile LARSMeasurement measurement;
    private volatile LARSStatus status;
    private volatile boolean limitMeasurementValid;
    private volatile boolean nearLimitActive;
    private volatile boolean farLimitActive;
    private volatile int limitDistanceMillimeters = INVALID_DISTANCE;
    private volatile int nearThresholdMillimeters = INVALID_DISTANCE;
    private volatile int farThresholdMillimeters = INVALID_DISTANCE;

    private int[] gridValues;
    private boolean[] gridFragmentsReceived;
    private int gridSequence = -1;
    private int gridExpectedFragments = 0;

    private int objectSequence = -1;
    private int objectCount = 0;
    private CoordinateFormat objectCoordinateFormat = CoordinateFormat.SPHERICAL;
    private CoordinateFrame objectCoordinateFrame = CoordinateFrame.SENSOR_RELATIVE;
    private LARSObject[] objects = new LARSObject[0];
    private boolean[] objectPositionReceived = new boolean[0];
    private boolean[] objectTrackReceived = new boolean[0];
    private boolean[] objectVelocityReceived = new boolean[0];
    private int[] objectCoordinates = new int[0];
    private int[] objectTrackIds = new int[0];
    private int[] objectAges = new int[0];
    private int[] objectMissed = new int[0];
    private int[] objectConfidence = new int[0];
    private boolean[] objectPredicted = new boolean[0];
    private int[] objectVelocities = new int[0];
    private boolean[] objectReceived = new boolean[0];

    /**
     * Creates a LARS CAN interface using Pennington Laboratories' assigned FRC identity.
     *
     * @param deviceId FRC CAN device ID, 0–62 (63 reserved)
     */
    public LARS(int deviceId) {
        validateDeviceId(deviceId);
        // Pennington Laboratories FRC manufacturer identity and LARS device type.
        this.manufacturerId = DEFAULT_MANUFACTURER_ID;
        this.deviceType = DEFAULT_DEVICE_TYPE;
        this.deviceId = deviceId;
        this.can = new CAN(deviceId, this.manufacturerId, this.deviceType);
    }

    /**
     * Creates a LARS CAN interface using an explicit FRC manufacturer and device type.
     *
     * @param deviceId FRC CAN device ID, 0–62 (63 reserved)
     * @param manufacturerId manufacturer ID, 0–255
     * @param deviceType FRC device type, 0–31
     */
    public LARS(int deviceId, int manufacturerId, int deviceType) {
        validateDeviceId(deviceId);
        if (manufacturerId < 0 || manufacturerId > 255) {
            throw new IllegalArgumentException("manufacturerId must be 0–255");
        }
        if (deviceType < 0 || deviceType > 31) {
            throw new IllegalArgumentException("deviceType must be 0–31");
        }
        this.manufacturerId = manufacturerId;
        this.deviceType = deviceType;
        this.deviceId = deviceId;
        this.can = new CAN(deviceId, manufacturerId, deviceType);
    }

    private static void validateDeviceId(int deviceId) {
        if (deviceId < 0 || deviceId > 62) {
            throw new IllegalArgumentException("deviceId must be 0–62 (63 is reserved)");
        }
    }

    /** Process newly received status, measurement, limit, grid, and object frames. */
    public void periodic() {
        readStatus();
        readMeasurement();
        readLimit();
        readGrid();
        readObjectMetadata();
        readObjectRecords();
        readObjectTrackMetadata();
        readObjectTrackVelocity();
        if (previousCan != null) {
            boolean newIdResponded = status != null &&
                    status.getReceivedAtNanos() >= deviceIdChangeStartedNanos;
            boolean timedOut = System.nanoTime() - deviceIdChangeStartedNanos > 500_000_000L;
            if (newIdResponded || timedOut) {
                previousCan.close();
                previousCan = null;
            }
        }
    }

    /** Request the latest completed dataset for the currently selected mode. */
    public void requestMeasurement() {
        sendCommand(LARSProtocol.CMD_REQUEST_MEASUREMENT);
    }

    /** Convenience alias for Forward Scan users. */
    public void requestDistance() {
        requestMeasurement();
    }

    /** Request the current limit-switch state and threshold values. */
    public void requestLimitState() {
        sendCommand(LARSProtocol.CMD_REQUEST_LIMIT);
    }

    /** Request a status response. A 50 Hz heartbeat is expected when CAN is enabled. */
    public void requestStatus() {
        sendCommand(LARSProtocol.CMD_REQUEST_STATUS);
    }

    public void setMode(Mode mode) {
        if (mode == null) throw new IllegalArgumentException("mode cannot be null");
        sendCommand(LARSProtocol.CMD_SET_MODE, mode.wireValue());
    }

    public void setBroadcastEnabled(boolean enabled) {
        sendCommand(LARSProtocol.CMD_SET_BROADCAST, enabled ? 1 : 0);
    }

    public void setMaximumBroadcastRateHz(int rateHz) {
        if (rateHz < 1 || rateHz > 60) {
            throw new IllegalArgumentException("Broadcast rate must be 1–60 Hz");
        }
        sendCommand(LARSProtocol.CMD_SET_BROADCAST_RATE, rateHz);
    }

    public void setCoordinateFormat(CoordinateFormat format) {
        if (format == null) throw new IllegalArgumentException("format cannot be null");
        sendCommand(LARSProtocol.CMD_SET_COORDINATE_FORMAT, format.wireValue());
    }

    /** Select whether object coordinates are relative to the sensor or robot. */
    public void setCoordinateFrame(CoordinateFrame frame) {
        if (frame == null) throw new IllegalArgumentException("frame cannot be null");
        sendCommand(LARSProtocol.CMD_SET_COORDINATE_FRAME, frame.wireValue());
    }

    /**
     * Reassign this sensor's CAN Device ID. The command is sent using the old
     * ID, then the host interface is rebound to the new ID. Save afterward to
     * retain the assignment across sensor power cycles.
     */
    public synchronized void setDeviceId(int newDeviceId) {
        validateDeviceId(newDeviceId);
        if (newDeviceId == deviceId) return;
        sendCommand(LARSProtocol.CMD_SET_DEVICE_ID, newDeviceId);
        if (previousCan != null) previousCan.close();
        previousCan = can;
        status = null;
        deviceIdChangeStartedNanos = System.nanoTime();
        deviceId = newDeviceId;
        can = new CAN(deviceId, manufacturerId, deviceType);
    }

    /** Persist the current sensor configuration and Device ID in STM32 flash. */
    public void saveConfiguration() {
        sendCommand(LARSProtocol.CMD_SAVE_CONFIGURATION);
    }

    public int getDeviceId() {
        return deviceId;
    }

    public void setMaximumObjectCount(int count) {
        if (count < 1 || count > 8) {
            throw new IllegalArgumentException("Object count must be 1–8");
        }
        sendCommand(LARSProtocol.CMD_SET_MAX_OBJECTS, count);
    }

    public void setSharpenerPercent(int percent) {
        if (percent < 0 || percent > 100) {
            throw new IllegalArgumentException("Sharpener must be 0–100 percent");
        }
        sendCommand(LARSProtocol.CMD_SET_SHARPENER, percent);
    }

    /**
     * Configure sensor-to-robot mounting transform.
     *
     * @param xMillimeters translation X, forward
     * @param yMillimeters translation Y, left
     * @param zMillimeters translation Z, up
     * @param rollDegrees rotation about X
     * @param pitchDegrees rotation about Y
     * @param yawDegrees rotation about Z
     */
    public void setMountingTransform(
            int xMillimeters,
            int yMillimeters,
            int zMillimeters,
            double rollDegrees,
            double pitchDegrees,
            double yawDegrees) {
        int transformSequence = nextSequence();
        byte[] first = LARSProtocol.command(
                LARSProtocol.CMD_SET_TRANSFORM_PART_0, transformSequence, 0, 0, 0, 0, 0, 0);
        LARSProtocol.putI16(first, 2, xMillimeters);
        LARSProtocol.putI16(first, 4, yMillimeters);
        LARSProtocol.putI16(first, 6, zMillimeters);
        can.writePacket(first, LARSProtocol.API_COMMAND);

        byte[] second = LARSProtocol.command(
                LARSProtocol.CMD_SET_TRANSFORM_PART_1, transformSequence, 0, 0, 0, 0, 0, 0);
        LARSProtocol.putI16(second, 2, toCentidegrees(rollDegrees));
        LARSProtocol.putI16(second, 4, toCentidegrees(pitchDegrees));
        LARSProtocol.putI16(second, 6, toCentidegrees(yawDegrees));
        can.writePacket(second, LARSProtocol.API_COMMAND);
    }

    public void setMountingTransformEnabled(boolean enabled) {
        sendCommand(LARSProtocol.CMD_ENABLE_TRANSFORM, enabled ? 1 : 0);
    }

    public boolean hasMeasurement() {
        return measurement != null && measurement.isValid();
    }

    public LARSMeasurement getMeasurement() {
        return measurement;
    }

    public double getDistanceMillimeters() {
        return measurement == null ? Double.NaN : measurement.getDistanceMillimeters();
    }

    public double getDistanceMeters() {
        return measurement == null ? Double.NaN : measurement.getDistanceMeters();
    }

    public double getHorizontalAngleDegrees() {
        return measurement == null ? Double.NaN : measurement.getHorizontalAngleDegrees();
    }

    public double getVerticalAngleDegrees() {
        return measurement == null ? Double.NaN : measurement.getVerticalAngleDegrees();
    }

    public LARSStatus getStatus() {
        return status;
    }

    /** True when a status/heartbeat frame has arrived within the last 250 ms. */
    public boolean isConnected() {
        LARSStatus current = status;
        return current != null && System.nanoTime() - current.getReceivedAtNanos()
                <= CONNECTION_TIMEOUT_NANOS;
    }

    public boolean isProtocolCompatible() {
        return status != null && status.isProtocolCompatible();
    }

    public boolean isSensorReady() {
        return status != null && status.isSensorReady();
    }

    public boolean hasSensorFault() {
        return status != null && status.hasSensorFault();
    }

    public boolean hasCanFault() {
        return status != null && status.hasCanFault();
    }

    public boolean isLimitMeasurementValid() {
        return limitMeasurementValid;
    }

    public boolean isNearLimitActive() {
        return nearLimitActive;
    }

    public boolean isFarLimitActive() {
        return farLimitActive;
    }

    public boolean isLimitActive() {
        return nearLimitActive || farLimitActive;
    }

    public int getLimitDistanceMillimeters() {
        return limitDistanceMillimeters;
    }

    /** Returns the reverse/near threshold configured by the PA0 reference network. */
    public int getNearThresholdMillimeters() {
        return nearThresholdMillimeters;
    }

    /** Returns the forward/far threshold configured by the PA1 reference network. */
    public int getFarThresholdMillimeters() {
        return farThresholdMillimeters;
    }

    /** Returns a copy of the latest complete row-major grid, or null if incomplete. */
    public int[] getGridDistancesMillimeters() {
        synchronized (this) {
            if (gridValues == null || !allTrue(gridFragmentsReceived)) return null;
            return gridValues.clone();
        }
    }

    /** Returns an immutable view of the latest complete tracked-object dataset, or an empty list. */
    public List<LARSObject> getObjects() {
        synchronized (this) {
            if (objects.length == 0 || !allTrue(objectReceived)) {
                return Collections.emptyList();
            }
            List<LARSObject> result = new ArrayList<>();
            Collections.addAll(result, objects);
            return Collections.unmodifiableList(result);
        }
    }

    /** Alias emphasizing that Object Detection records include persistent track state. */
    public List<LARSObject> getTrackedObjects() {
        return getObjects();
    }

    private void readStatus() {
        if (!can.readPacketNew(LARSProtocol.API_STATUS, rx) || rx.length < 8) return;
        int flags = LARSProtocol.u8(rx.data[3]);
        status = new LARSStatus(
                LARSProtocol.u8(rx.data[0]),
                LARSProtocol.u8(rx.data[1]),
                Mode.fromWire(LARSProtocol.u8(rx.data[2])),
                flags,
                LARSProtocol.u8(rx.data[4]),
                LARSProtocol.u8(rx.data[5]),
                LARSProtocol.u8(rx.data[6]),
                LARSProtocol.u8(rx.data[7]),
                System.nanoTime());
    }

    private void readMeasurement() {
        if (!can.readPacketNew(LARSProtocol.API_MEASUREMENT, rx) || rx.length < 8) return;
        int distance = LARSProtocol.u16(rx.data[2], rx.data[3]);
        boolean valid = distance != INVALID_DISTANCE && (LARSProtocol.u8(rx.data[1]) & 0x01) != 0;
        measurement = new LARSMeasurement(
                LARSProtocol.u8(rx.data[0]),
                valid,
                distance,
                LARSProtocol.i16(rx.data[4], rx.data[5]) / 100.0,
                LARSProtocol.i16(rx.data[6], rx.data[7]) / 100.0,
                System.nanoTime());
    }

    private void readLimit() {
        if (!can.readPacketNew(LARSProtocol.API_LIMIT, rx) || rx.length < 8) return;
        int flags = LARSProtocol.u8(rx.data[1]);
        limitMeasurementValid = (flags & 0x04) != 0;
        nearLimitActive = (flags & 0x01) != 0;
        farLimitActive = (flags & 0x02) != 0;
        limitDistanceMillimeters = LARSProtocol.u16(rx.data[2], rx.data[3]);
        nearThresholdMillimeters = LARSProtocol.u16(rx.data[4], rx.data[5]);
        farThresholdMillimeters = LARSProtocol.u16(rx.data[6], rx.data[7]);
    }

    private void readGrid() {
        int count = status != null && status.getMode() == Mode.GRID_4X4 ? 16
                : status != null && status.getMode() == Mode.GRID_8X8 ? 64 : 0;
        if (count == 0) return;
        int expected = (count + 2) / 3;
        for (int fragment = 0; fragment < expected; fragment++) {
            if (!can.readPacketNew(LARSProtocol.API_GRID_FRAGMENT_BASE + fragment, rx) || rx.length < 8) continue;
            int sequence = LARSProtocol.u8(rx.data[0]);
            int receivedFragment = LARSProtocol.u8(rx.data[1]);
            if (receivedFragment != fragment) continue;
            synchronized (this) {
                if (gridSequence != sequence) {
                    if (!LARSProtocol.isNewerSequence(sequence, gridSequence)) continue;
                    gridSequence = sequence;
                    gridExpectedFragments = expected;
                    gridValues = new int[count];
                    gridFragmentsReceived = new boolean[expected];
                } else if (gridValues == null || gridValues.length != count) {
                    gridExpectedFragments = expected;
                    gridValues = new int[count];
                    gridFragmentsReceived = new boolean[expected];
                }
                int start = fragment * 3;
                for (int i = 0; i < 3 && start + i < count; i++) {
                    gridValues[start + i] = LARSProtocol.u16(rx.data[2 + 2 * i], rx.data[3 + 2 * i]);
                }
                gridFragmentsReceived[fragment] = true;
            }
        }
    }

    private void readObjectMetadata() {
        if (!can.readPacketNew(LARSProtocol.API_OBJECT_META, rx) || rx.length < 8) return;
        int sequence = LARSProtocol.u8(rx.data[0]);
        int count = Math.min(8, LARSProtocol.u8(rx.data[1]));
        CoordinateFormat format = CoordinateFormat.fromWire(LARSProtocol.u8(rx.data[2]));
        CoordinateFrame frame = CoordinateFrame.fromWire(LARSProtocol.u8(rx.data[3]));
        if (format == null || frame == null) return;
        synchronized (this) {
            objectSequence = sequence;
            objectCount = count;
            objectCoordinateFormat = format;
            objectCoordinateFrame = frame;
            objects = new LARSObject[count];
            objectPositionReceived = new boolean[count];
            objectTrackReceived = new boolean[count];
            objectVelocityReceived = new boolean[count];
            objectCoordinates = new int[count * 3];
            objectTrackIds = new int[count];
            objectAges = new int[count];
            objectMissed = new int[count];
            objectConfidence = new int[count];
            objectPredicted = new boolean[count];
            objectVelocities = new int[count * 3];
            objectReceived = new boolean[count];
        }
    }

    private void readObjectRecords() {
        for (int index = 0; index < objectCount; index++) {
            if (!can.readPacketNew(LARSProtocol.API_OBJECT_POSITION_BASE + index, rx) || rx.length < 8) continue;
            int sequence = LARSProtocol.u8(rx.data[0]);
            int slot = LARSProtocol.u8(rx.data[1]);
            synchronized (this) {
                if (sequence != objectSequence || slot != index || index >= objectCount) continue;
                objectCoordinates[index * 3] = LARSProtocol.i16(rx.data[2], rx.data[3]);
                objectCoordinates[index * 3 + 1] = LARSProtocol.i16(rx.data[4], rx.data[5]);
                objectCoordinates[index * 3 + 2] = LARSProtocol.i16(rx.data[6], rx.data[7]);
                objectPositionReceived[index] = true;
                assembleObject(index);
            }
        }
    }

    private void readObjectTrackMetadata() {
        for (int index = 0; index < objectCount; index++) {
            if (!can.readPacketNew(LARSProtocol.API_TRACK_META_BASE + index, rx) || rx.length < 8) continue;
            int sequence = LARSProtocol.u8(rx.data[0]);
            int slot = LARSProtocol.u8(rx.data[1]);
            synchronized (this) {
                if (sequence != objectSequence || slot != index || index >= objectCount) continue;
                objectTrackIds[index] = LARSProtocol.u8(rx.data[2]);
                objectAges[index] = LARSProtocol.u8(rx.data[3]);
                objectMissed[index] = LARSProtocol.u8(rx.data[4]);
                objectConfidence[index] = LARSProtocol.u8(rx.data[5]);
                objectPredicted[index] = (LARSProtocol.u8(rx.data[6]) & 0x01) != 0;
                objectTrackReceived[index] = true;
                assembleObject(index);
            }
        }
    }

    private void readObjectTrackVelocity() {
        for (int index = 0; index < objectCount; index++) {
            if (!can.readPacketNew(LARSProtocol.API_TRACK_VELOCITY_BASE + index, rx) || rx.length < 8) continue;
            int sequence = LARSProtocol.u8(rx.data[0]);
            int slot = LARSProtocol.u8(rx.data[1]);
            synchronized (this) {
                if (sequence != objectSequence || slot != index || index >= objectCount) continue;
                objectVelocities[index * 3] = LARSProtocol.i16(rx.data[2], rx.data[3]);
                objectVelocities[index * 3 + 1] = LARSProtocol.i16(rx.data[4], rx.data[5]);
                objectVelocities[index * 3 + 2] = LARSProtocol.i16(rx.data[6], rx.data[7]);
                objectVelocityReceived[index] = true;
                assembleObject(index);
            }
        }
    }

    private void assembleObject(int index) {
        if (!objectPositionReceived[index] || !objectTrackReceived[index] || !objectVelocityReceived[index]) return;
        int a = objectCoordinates[index * 3];
        int b = objectCoordinates[index * 3 + 1];
        int c = objectCoordinates[index * 3 + 2];
        double first = objectCoordinateFormat == CoordinateFormat.SPHERICAL ? a / 100.0 : a;
        double second = objectCoordinateFormat == CoordinateFormat.SPHERICAL ? b / 100.0 : b;
        objects[index] = new LARSObject(index, objectTrackIds[index], objectAges[index],
                objectMissed[index], objectConfidence[index], objectPredicted[index],
                objectCoordinateFormat, objectCoordinateFrame,
                first, second, c, objectVelocities[index * 3], objectVelocities[index * 3 + 1],
                objectVelocities[index * 3 + 2]);
        objectReceived[index] = true;
    }

    private void sendCommand(int opcode, int... args) {
        can.writePacket(LARSProtocol.command(opcode, nextSequence(), args), LARSProtocol.API_COMMAND);
    }

    private int nextSequence() {
        int result = nextSequence & 0xFF;
        nextSequence = (nextSequence + 1) & 0xFF;
        return result;
    }

    private static int toCentidegrees(double degrees) {
        if (!Double.isFinite(degrees) || degrees < -327.68 || degrees > 327.67) {
            throw new IllegalArgumentException("Angles must be finite and within -327.68 to 327.67 degrees");
        }
        return (int) Math.round(degrees * 100.0);
    }

    private static boolean allTrue(boolean[] values) {
        if (values == null || values.length == 0) return false;
        for (boolean value : values) if (!value) return false;
        return true;
    }

    @Override
    public void close() {
        can.close();
        if (previousCan != null) {
            previousCan.close();
            previousCan = null;
        }
    }
}

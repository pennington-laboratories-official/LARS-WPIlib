package com.penningtonlabs.lars;

/** Latest status and heartbeat information reported by a LARS sensor. */
public final class LARSStatus {
    private final int protocolMajor;
    private final int protocolMinor;
    private final LARS.Mode mode;
    private final boolean sensorReady;
    private final boolean canEnabled;
    private final boolean broadcastEnabled;
    private final boolean measurementAvailable;
    private final boolean sensorFault;
    private final boolean canFault;
    private final int lastAcceptedCommandSequence;
    private final int errorCode;
    private final int firmwareMajor;
    private final int firmwareMinor;
    private final long receivedAtNanos;

    LARSStatus(
            int protocolMajor,
            int protocolMinor,
            LARS.Mode mode,
            int flags,
            int lastAcceptedCommandSequence,
            int errorCode,
            int firmwareMajor,
            int firmwareMinor,
            long receivedAtNanos) {
        this.protocolMajor = protocolMajor;
        this.protocolMinor = protocolMinor;
        this.mode = mode;
        this.sensorReady = (flags & 0x01) != 0;
        this.canEnabled = (flags & 0x02) != 0;
        this.broadcastEnabled = (flags & 0x04) != 0;
        this.measurementAvailable = (flags & 0x08) != 0;
        this.sensorFault = (flags & 0x10) != 0;
        this.canFault = (flags & 0x20) != 0;
        this.lastAcceptedCommandSequence = lastAcceptedCommandSequence;
        this.errorCode = errorCode;
        this.firmwareMajor = firmwareMajor;
        this.firmwareMinor = firmwareMinor;
        this.receivedAtNanos = receivedAtNanos;
    }

    public int getProtocolMajor() { return protocolMajor; }
    public int getProtocolMinor() { return protocolMinor; }
    /** True when the reported protocol major is supported by this library. */
    public boolean isProtocolCompatible() { return protocolMajor == 1; }
    public LARS.Mode getMode() { return mode; }
    public boolean isSensorReady() { return sensorReady; }
    public boolean isCanEnabled() { return canEnabled; }
    public boolean isBroadcastEnabled() { return broadcastEnabled; }
    public boolean isMeasurementAvailable() { return measurementAvailable; }
    public boolean hasSensorFault() { return sensorFault; }
    public boolean hasCanFault() { return canFault; }
    public int getLastAcceptedCommandSequence() { return lastAcceptedCommandSequence; }
    public int getErrorCode() { return errorCode; }
    public int getFirmwareMajor() { return firmwareMajor; }
    public int getFirmwareMinor() { return firmwareMinor; }
    public long getReceivedAtNanos() { return receivedAtNanos; }
}

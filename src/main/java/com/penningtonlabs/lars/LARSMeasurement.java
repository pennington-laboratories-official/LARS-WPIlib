package com.penningtonlabs.lars;

/** Immutable representation of one completed LARS forward measurement. */
public final class LARSMeasurement {
    private final int sequence;
    private final boolean valid;
    private final double distanceMillimeters;
    private final double horizontalAngleDegrees;
    private final double verticalAngleDegrees;
    private final long receivedAtNanos;

    LARSMeasurement(
            int sequence,
            boolean valid,
            double distanceMillimeters,
            double horizontalAngleDegrees,
            double verticalAngleDegrees,
            long receivedAtNanos) {
        this.sequence = sequence;
        this.valid = valid;
        this.distanceMillimeters = distanceMillimeters;
        this.horizontalAngleDegrees = horizontalAngleDegrees;
        this.verticalAngleDegrees = verticalAngleDegrees;
        this.receivedAtNanos = receivedAtNanos;
    }

    public int getSequence() {
        return sequence;
    }

    public boolean isValid() {
        return valid;
    }

    public double getDistanceMillimeters() {
        return distanceMillimeters;
    }

    public double getDistanceMeters() {
        return distanceMillimeters / 1000.0;
    }

    public double getHorizontalAngleDegrees() {
        return horizontalAngleDegrees;
    }

    public double getVerticalAngleDegrees() {
        return verticalAngleDegrees;
    }

    public long getReceivedAtNanos() {
        return receivedAtNanos;
    }
}

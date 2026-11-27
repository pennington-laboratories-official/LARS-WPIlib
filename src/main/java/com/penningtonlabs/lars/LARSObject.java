package com.penningtonlabs.lars;

/** A tracked object in the latest complete LARS Object Detection dataset. */
public final class LARSObject {
    private final int index;
    private final int trackId;
    private final int ageFrames;
    private final int missedFrames;
    private final int confidencePercent;
    private final boolean predicted;
    private final LARS.CoordinateFormat coordinateFormat;
    private final LARS.CoordinateFrame coordinateFrame;
    private final double coordinate1, coordinate2, coordinate3;
    private final double velocityXMillimetersPerSecond;
    private final double velocityYMillimetersPerSecond;
    private final double velocityZMillimetersPerSecond;

    LARSObject(int index, int trackId, int ageFrames, int missedFrames, int confidencePercent,
            boolean predicted, LARS.CoordinateFormat coordinateFormat, LARS.CoordinateFrame coordinateFrame,
            double coordinate1, double coordinate2, double coordinate3,
            double velocityX, double velocityY, double velocityZ) {
        this.index = index;
        this.trackId = trackId;
        this.ageFrames = ageFrames;
        this.missedFrames = missedFrames;
        this.confidencePercent = confidencePercent;
        this.predicted = predicted;
        this.coordinateFormat = coordinateFormat;
        this.coordinateFrame = coordinateFrame;
        this.coordinate1 = coordinate1;
        this.coordinate2 = coordinate2;
        this.coordinate3 = coordinate3;
        this.velocityXMillimetersPerSecond = velocityX;
        this.velocityYMillimetersPerSecond = velocityY;
        this.velocityZMillimetersPerSecond = velocityZ;
    }

    /** Position of this record within the current dataset (0..7). */
    public int getIndex() { return index; }
    /** Persistent association ID; remains stable while the tracker maintains the track. */
    public int getTrackId() { return trackId; }
    /** Number of consecutive matched measurements, saturating at 255. */
    public int getAgeFrames() { return ageFrames; }
    /** Consecutive missed frames; published records are normally zero. */
    public int getMissedFrames() { return missedFrames; }
    /** Heuristic cluster/track confidence from 0 to 100; not a probability. */
    public int getConfidencePercent() { return confidencePercent; }
    /** True when this position is a short-horizon prediction during an occlusion. */
    public boolean isPredicted() { return predicted; }
    public LARS.CoordinateFormat getCoordinateFormat() { return coordinateFormat; }
    public LARS.CoordinateFrame getCoordinateFrame() { return coordinateFrame; }
    /** Spherical: azimuth degrees. Cartesian: X millimeters. */
    public double getCoordinate1() { return coordinate1; }
    /** Spherical: elevation degrees. Cartesian: Y millimeters. */
    public double getCoordinate2() { return coordinate2; }
    /** Spherical: range millimeters. Cartesian: Z millimeters. */
    public double getCoordinate3() { return coordinate3; }
    public double getAzimuthDegrees() { requireFormat(LARS.CoordinateFormat.SPHERICAL); return coordinate1; }
    public double getElevationDegrees() { requireFormat(LARS.CoordinateFormat.SPHERICAL); return coordinate2; }
    public double getDistanceMillimeters() { requireFormat(LARS.CoordinateFormat.SPHERICAL); return coordinate3; }
    public double getXMillimeters() { requireFormat(LARS.CoordinateFormat.CARTESIAN); return coordinate1; }
    public double getYMillimeters() { requireFormat(LARS.CoordinateFormat.CARTESIAN); return coordinate2; }
    public double getZMillimeters() { requireFormat(LARS.CoordinateFormat.CARTESIAN); return coordinate3; }
    /** Cartesian velocity components in the selected coordinate frame, in mm/s. */
    public double getVelocityXMillimetersPerSecond() { return velocityXMillimetersPerSecond; }
    public double getVelocityYMillimetersPerSecond() { return velocityYMillimetersPerSecond; }
    public double getVelocityZMillimetersPerSecond() { return velocityZMillimetersPerSecond; }

    private void requireFormat(LARS.CoordinateFormat expected) {
        if (coordinateFormat != expected) throw new IllegalStateException("Object coordinates are not " + expected + ".");
    }
}

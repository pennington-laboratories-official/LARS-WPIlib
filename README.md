# LARS WPILib

**The official Java library for the Pennington Laboratories Limit Adaptive Ranging System.**

LARS WPILib provides a Java interface to a LARS sensor over the roboRIO FRC CAN bus. Teams can use the library API without constructing CAN frames or decoding payloads themselves.

## Installation

LARS is distributed as a WPILib vendor dependency for the 2026 season.

1. Open the robot project in WPILib VS Code.
2. Open the Command Palette and run **WPILib: Manage Vendor Libraries**.
3. Select **Install new libraries (online)**.
4. Paste this vendor JSON URL:

   `https://raw.githubusercontent.com/Pennington-Laboratories-Official/LARS-WPILib/main/vendordeps/PenningtonLARS.json`

5. Select Pennington Laboratories LARS and allow Gradle to sync.

The online installer retrieves the vendor JSON. The JSON then resolves the Java library artifact from JitPack. The `v1.4.0` Git tag must be published and successfully built by JitPack before installation can complete.

## Quick start

```java
import com.penningtonlabs.lars.LARS;
import com.penningtonlabs.lars.LARS.Mode;
import com.penningtonlabs.lars.LARSObject;
import edu.wpi.first.wpilibj.TimedRobot;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;

public class Robot extends TimedRobot {
    private final LARS frontSensor = new LARS(0);

    @Override
    public void robotInit() {
        frontSensor.setMode(Mode.FORWARD_SCAN);
        frontSensor.requestStatus();
    }

    @Override
    public void robotPeriodic() {
        // Process incoming CAN frames and update cached sensor data.
        frontSensor.periodic();
    }

    @Override
    public void teleopPeriodic() {
        // Request the latest completed sensor measurement.
        frontSensor.requestDistance();

        if (frontSensor.hasMeasurement()) {
            SmartDashboard.putNumber(
                "LARS/Distance (mm)",
                frontSensor.getDistanceMillimeters()
            );
        }
    }

    @Override
    public void close() {
        frontSensor.close();
    }
}
```

`requestDistance()` requests the most recently completed sensor measurement. It does **not** trigger a new ranging acquisition. Call `periodic()` regularly (normally from `robotPeriodic()`) to process incoming frames and update cached values.

## Modes and data

The library exposes five sensor modes:

- `FORWARD_SCAN` — forward distance measurement
- `LIMIT_SWITCH` — near/far limit state and threshold values
- `GRID_4X4` — 4×4 distance grid
- `GRID_8X8` — 8×8 distance grid
- `OBJECT_DETECTION` — tracked object records

### Limit Switch configuration

Limit Switch mode reads two analog reference channels. The reverse/near threshold is read on PA0 from the combined RC + RF reference network; the forward/far threshold is read on PA1 from the combined FC + FF reference network. Each fine/coarse pair is electrically combined and is treated as one adjustment on its ADC channel.

```java
frontSensor.setMode(LARS.Mode.LIMIT_SWITCH);
frontSensor.requestLimitState();

if (frontSensor.isLimitActive()) {
    // A configured near or far threshold has been reached.
}

int nearMm = frontSensor.getNearThresholdMillimeters();
int farMm = frontSensor.getFarThresholdMillimeters();
```

### Grid data

```java
frontSensor.setMode(LARS.Mode.GRID_8X8);
frontSensor.requestMeasurement();

int[] distancesMm = frontSensor.getGridDistancesMillimeters();
```

The grid getter returns the latest complete row-major dataset, or `null` until all fragments for a dataset have arrived. Invalid zones use `0xFFFF`.

### Object detection and tracking

```java
frontSensor.setMode(LARS.Mode.OBJECT_DETECTION);
frontSensor.setCoordinateFormat(LARS.CoordinateFormat.CARTESIAN);
frontSensor.setCoordinateFrame(LARS.CoordinateFrame.ROBOT_RELATIVE);
frontSensor.setMaximumObjectCount(8);
frontSensor.requestMeasurement();

for (LARSObject object : frontSensor.getTrackedObjects()) {
    double xMm = object.getXMillimeters();
    double yMm = object.getYMillimeters();
    double zMm = object.getZMillimeters();
    double vxMmPerSecond = object.getVelocityXMillimetersPerSecond();
}
```

Track IDs are short-lived local associations, not semantic identities. In crowded scenes, tracks can merge, split, or be reassigned. Predicted positions may be published briefly during occlusion; check `object.isPredicted()` before using them for control.

### Optional broadcast mode

Polling is the default. To enable sensor-initiated measurement broadcasts:

```java
frontSensor.setBroadcastEnabled(true);
frontSensor.setMaximumBroadcastRateHz(60);
```

The sensor sends new data when available, subject to the active mode's frame rate and configured maximum rate.

### CAN device identity

The one-argument constructor uses Pennington Laboratories manufacturer ID 21 and Distance Sensor device type 6:

```java
LARS sensor = new LARS(0);
```

The device ID range is 0–62; 63 is reserved. To reassign and persist a device ID:

```java
sensor.setDeviceId(12);
sensor.saveConfiguration();
```

## Analog output

The analog distance output is provided on DAC1 (PA4) and is available by default, including when CAN is enabled but no host commands are being sent. In Limit Switch mode, the analog output overlays a 500 Hz pulse when the near/reverse limit is active and a 1 kHz pulse when the far/forward limit is active. The pulse high level follows the same 0–3.3 V distance transfer function; the low level is 0 V.

When a host CAN command frame is received, or measurement broadcasting is enabled, CAN takes priority and the analog output is driven to 0 V. When broadcasting is disabled, analog output resumes 250 ms after the last host command. The WPILib API communicates over CAN; it does not read the separate analog output.

## Compatibility and validation

LARS WPILib 1.4.0 targets WPILib 2026.2.2 and Java 17. The repository includes protocol unit tests and a CI build workflow. Those checks do not establish physical sensor/roboRIO interoperability; validate the complete sensor, firmware, wiring, and robot CAN bus on hardware before relying on it in competition. Object-angle projection uses nominal grid field estimates and requires optical calibration for precision applications.

## Repository layout

```text
LARS-WPILib/
├── src/main/java/com/penningtonlabs/lars/
│   ├── LARS.java
│   ├── LARSMeasurement.java
│   ├── LARSObject.java
│   ├── LARSStatus.java
│   └── LARSProtocol.java
├── src/test/java/com/penningtonlabs/lars/
├── vendordeps/
│   └── PenningtonLARS.json
├── examples/
├── docs/
│   └── CAN-PROTOCOL.md
├── build.gradle
└── README.md
```

## Building from source

Requires JDK 17 and Gradle.

```bash
gradle clean test build
```

The project targets WPILib 2026.2.2.

## CAN protocol

See [docs/CAN-PROTOCOL.md](docs/CAN-PROTOCOL.md) for CAN identifiers, message layouts, command opcodes, coordinate conventions, and timing behavior.

## License

MIT. See [LICENSE](LICENSE).

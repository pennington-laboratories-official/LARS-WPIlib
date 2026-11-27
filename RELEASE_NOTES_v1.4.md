# LARS WPILib 1.4.0

- Updated the default FRC CAN manufacturer identity to Pennington Laboratories ID 21 (device type 6).
- Synchronized the package and vendor dependency version to 1.4.0.
- Documented the paired FC/FF and RC/RF reference networks and their PA1/PA0 channels.
- Documented the firmware's 500 Hz near-limit and 1 kHz far-limit analog pulse behavior, distance-amplitude mapping, and 250 ms CAN-to-analog handoff.
- No CAN wire-format changes; the CAN protocol remains major 1, minor 0.
- Added a WPILib 2026 vendor dependency JSON backed by the JitPack artifact `com.github.Pennington-Laboratories-Official:LARS-WPILib:v1.4.0`.

The repository's automated build and protocol unit tests do not replace physical validation. Verify sensor/roboRIO interoperability and optical calibration on the target hardware before competition use.

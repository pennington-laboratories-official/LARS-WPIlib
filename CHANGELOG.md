# Changelog

## 1.4.2 - firmware confirmation

- Firmware 1.4.2 verified on LARS hardware V4.0.
- Minor fixes in CAN implementation added to accommodate frame dropouts and noise.

## 1.4.0 — limit references and analog handoff

- Updated the default FRC CAN manufacturer identity to Pennington Laboratories ID 21 (device type 6).
- Documented the combined FC + FF forward/far and RC + RF reverse/near reference networks on PA1 and PA0.
- Documented 500 Hz near-limit and 1 kHz far-limit analog pulses, distance-amplitude mapping, and 250 ms CAN-to-analog handoff.
- Synchronized the WPILib package and firmware release version to 1.4.0.
- CAN wire protocol remains version 1.0; no CAN payload format changes.

## 1.3.0 — object tracking and protocol v1.0

- Added short-lived object track IDs, track age, confidence, missed-frame count, and Cartesian velocity estimates.
- Added per-slot CAN API IDs for grid fragments and object position, metadata, and velocity records.
- Added `getTrackedObjects()` and track/velocity accessors to `LARSObject`.

## 0.1.0 — development foundation

- Initial Java WPILib user-side library.
- WPILib CAN transport wrapper.
- Initial command and response protocol.
- Measurement, limit, grid, and object data models.

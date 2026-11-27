# LARS CAN Protocol — V1.0

**Status: coordinated firmware/library source contract; hardware validation pending.**

This document defines the public CAN contract between the roboRIO and a LARS sensor. The current STM32 and WPILib source trees implement these message definitions, but physical-bus and sensor interoperability tests are still required.

## Transport

- FRC CAN addressing, using WPILib's `edu.wpi.first.wpilibj.CAN` interface.
- **29-bit extended CAN identifiers** using the FIRST field layout.
- Classic CAN, maximum 8 data bytes per frame.
- 1 Mbps target bus rate.
- No CAN FD.
- The device ID is configured by the robot team (0–62); ID 63 is reserved for broadcast use and must not be assigned to a sensor. A newly commissioned sensor defaults to ID 0. Send `Set Device ID` while addressed at its current ID, wait for a heartbeat on the new ID, then send `Save configuration` to persist the new assignment.
- FRC identity: Pennington Laboratories manufacturer `21`, Distance Sensor device type `6`.
- The firmware and WPILib package use Pennington Laboratories manufacturer ID `21`.

WPILib's CAN `apiId` is a 10-bit value. The API IDs below are relative to the configured CAN device identity.

## API IDs

| API ID | Direction | Name |
|---:|---|---|
| `0x100` | roboRIO → LARS | Command |
| `0x101` | LARS → roboRIO | Status / heartbeat |
| `0x102` | LARS → roboRIO | Forward measurement |
| `0x103` | LARS → roboRIO | Limit state |
| `0x120` | LARS → roboRIO | Object dataset metadata |
| `0x130`–`0x137` | LARS → roboRIO | Object position slots 0–7 |
| `0x138`–`0x13F` | LARS → roboRIO | Track metadata slots 0–7 |
| `0x140`–`0x147` | LARS → roboRIO | Track velocity slots 0–7 |
| `0x150`–`0x165` | LARS → roboRIO | Grid fragments 0–21 |

## Command frame — `0x100`

All multi-byte values are little-endian. Unused bytes are zero.

| Byte | Meaning |
|---:|---|
| 0 | Opcode |
| 1 | Sequence number, rolling 0–255 |
| 2–7 | Opcode arguments |

| Opcode | Name | Arguments |
|---:|---|---|
| `0x01` | Request measurement | None |
| `0x02` | Set mode | Byte 2: mode |
| `0x03` | Request limit state | None |
| `0x04` | Request status | None |
| `0x05` | Set broadcast | Byte 2: 0 off / 1 on |
| `0x06` | Set maximum broadcast rate | Byte 2: Hz, 1–60 |
| `0x07` | Set coordinate format | Byte 2: 0 spherical / 1 Cartesian |
| `0x08` | Set maximum object count | Byte 2: 1–8 |
| `0x09` | Set sharpener | Byte 2: percent, 0–100 |
| `0x0A` | Set mounting transform part 0 | Bytes 2–7: X/Y/Z offsets, signed mm |
| `0x0B` | Set mounting transform part 1 | Bytes 2–7: roll/pitch/yaw, signed centidegrees |
| `0x0C` | Enable mounting transform | Byte 2: 0 off / 1 on |
| `0x0D` | Set coordinate frame | Byte 2: 0 sensor-relative / 1 robot-relative |
| `0x0E` | Set Device ID | Byte 2: new Device ID, 0–62 |
| `0x0F` | Save configuration | No arguments; persists current settings and Device ID |

Mode values:

| Value | Mode |
|---:|---|
| 0 | Forward Scan |
| 1 | Limit Switch |
| 2 | 4×4 |
| 3 | 8×8 |
| 4 | Object Detection |

A command sequence number is echoed in the relevant response where practical. The sequence number is for correlation, not a transport-level acknowledgement guarantee. The two mounting-transform part commands use the same sequence number and must be treated as one configuration update.

## Status frame — `0x101`

| Byte | Meaning |
|---:|---|
| 0 | Protocol major |
| 1 | Protocol minor |
| 2 | Active mode |
| 3 | Status flags |
| 4 | Last accepted command sequence |
| 5 | Error code |
| 6 | Firmware major |
| 7 | Firmware minor |

Status flags:

- Bit 0: sensor ready
- Bit 1: CAN enabled
- Bit 2: broadcast enabled
- Bit 3: measurement available
- Bit 4: sensor fault
- Bit 5: CAN/controller fault

When CAN is enabled, the sensor sends a 50 Hz heartbeat/status frame. In analog-only mode, CAN is disabled and no heartbeat is expected. A missing heartbeat alone cannot prove a physical cable fault; the host should report a communication timeout rather than claiming a specific wiring failure.

## Measurement frame — `0x102`

| Byte | Meaning |
|---:|---|
| 0 | Measurement sequence |
| 1 | Flags (bit 0 = valid measurement) |
| 2–3 | Distance, unsigned mm |
| 4–5 | Horizontal angle, signed centidegrees |
| 6–7 | Vertical angle, signed centidegrees |

`0xFFFF` is reserved for invalid distance. Angle values are signed. Forward Scan uses the center measurement; the firmware specification defines the center-zone selection.

## Limit frame — `0x103`

| Byte | Meaning |
|---:|---|
| 0 | Measurement sequence |
| 1 | Limit flags |
| 2–3 | Distance, unsigned mm |
| 4–5 | Near threshold, unsigned mm |
| 6–7 | Far threshold, unsigned mm |

Limit flags:

- Bit 0: near limit active
- Bit 1: far limit active
- Bit 2: measurement valid

## Grid fragment — `0x150` + fragment index

Each frame contains three unsigned 16-bit millimeter values.

| Byte | Meaning |
|---:|---|
| 0 | Dataset sequence |
| 1 | Fragment index |
| 2–3 | Zone value 0 |
| 4–5 | Zone value 1 |
| 6–7 | Zone value 2 |

Values are serialized in row-major order. `0xFFFF` means invalid zone. The API ID is `0x150 + fragment index`, giving each fragment a distinct WPILib receive slot. The receiver derives the expected fragment count from the selected mode: 6 fragments for 4×4 and 22 fragments for 8×8. The final fragment may contain one or two values; unused values are `0xFFFF`. A new dataset sequence replaces any incomplete prior dataset.

## Object dataset metadata — `0x120`

| Byte | Meaning |
|---:|---|
| 0 | Dataset sequence |
| 1 | Object count, 0–8 |
| 2 | Coordinate format: 0 spherical / 1 Cartesian |
| 3 | Coordinate frame: 0 sensor-relative / 1 robot-relative |
| 4–7 | Reserved |

## Object position record — `0x130` + dataset slot

| Byte | Meaning |
|---:|---|
| 0 | Dataset sequence |
| 1 | Dataset slot, 0–7 |
| 2–3 | Coordinate 1 |
| 4–5 | Coordinate 2 |
| 6–7 | Coordinate 3 |

The API ID is `0x130 + dataset slot`. For spherical format, coordinates are azimuth centidegrees, elevation centidegrees, and distance mm. For Cartesian format, coordinates are X, Y, and Z in signed millimeters. The dataset slot is only a position within this dataset; it is not the persistent track ID.


## Track metadata — `0x138` + dataset slot

One frame is sent for each object after its position record. The API ID is `0x138 + dataset slot`.

| Byte | Meaning |
|---:|---|
| 0 | Dataset sequence |
| 1 | Dataset slot, 0–7 |
| 2 | Persistent track ID, 1–255 (0 is invalid) |
| 3 | Track age in matched frames, saturating at 255 |
| 4 | Consecutive missed frames at publication (normally 0) |
| 5 | Heuristic confidence, 0–100 (not a statistical probability) |
| 6 | Track flags (bit 0 = predicted position during occlusion) |
| 7 | Reserved, zero |

## Track velocity — `0x140` + dataset slot

One frame is sent for each object after its track metadata. The API ID is `0x140 + dataset slot`.

| Byte | Meaning |
|---:|---|
| 0 | Dataset sequence |
| 1 | Dataset slot, 0–7 |
| 2–3 | Velocity X, signed mm/s |
| 4–5 | Velocity Y, signed mm/s |
| 6–7 | Velocity Z, signed mm/s |

Velocity is always Cartesian, even when position is configured as spherical. Its axes follow the selected coordinate frame: sensor-relative (horizontal, vertical, forward) or robot-relative (forward, left, up). Mounting rotation is applied for robot-relative velocity; translation is not applied to a vector.

During up to three missed frames, the firmware may publish a constant-velocity predicted position with the predicted flag set and confidence reduced. Callers should decide whether predicted records are appropriate for closed-loop control. Track IDs are maintained by nearest-neighbor association in sensor Cartesian space. The tracker uses a 350 mm initial association gate that grows by 0.75 mm per elapsed millisecond up to 900 mm, low-pass filters velocity (45% new estimate / 55% previous estimate), retains unmatched tracks for up to three missed frames, and expires any track after a 500 ms measurement gap. IDs are unique among active tracks, not globally unique across power cycles; a track ID may be reused after wraparound. A new physical object can inherit a previous ID if it enters the association gate, and close objects may merge because the input is a low-resolution depth grid. Treat IDs as short-lived local tracks, not semantic identities.

## Timing and data policy

- Polling is the default. A request returns the most recently completed sensor result; it must not trigger a new ranging acquisition.
- Broadcast is disabled by default.
- When broadcast is enabled, the sensor sends a result as soon as new data is available, limited by the configured maximum broadcast rate (up to 60 Hz) and the active mode's actual frame rate.
- Do not queue stale datasets. If the host is behind, the newest complete measurement takes priority.
- A CAN communication fault must not stop ranging or analog output.
- In analog-only mode, do not send heartbeat frames or report a CAN fault.

## Coordinate convention

Sensor-relative convention:

- X: horizontal angle axis (positive left)
- Y: vertical angle axis (positive up)
- Z: forward range axis

Robot-relative convention:

- X: forward
- Y: left
- Z: up
- Distance: millimeters
- Angles: degrees at the public API; centidegrees on CAN

The host selects both coordinate format and coordinate frame independently. Object clustering uses neighboring valid zones with a range-continuity threshold of 250 mm. The current firmware uses a nominal 45° horizontal and vertical grid field estimate; this angular projection requires calibration against the actual optical/mechanical assembly before precision use. The optional mounting transform is applied only when robot-relative coordinates are selected and the transform is enabled. Rotation order is `Rz(yaw) * Ry(pitch) * Rx(roll)`, followed by translation. The public API reports both selected settings with each object record.

## Versioning

The protocol major version changes for incompatible wire-format changes. The minor version changes for backward-compatible additions. Protocol 1.0 uses unique API IDs per grid fragment and per object slot so WPILib `readPacketNew()` cannot overwrite repeated fragments sharing one API ID. A library should reject or flag an unsupported major version rather than silently interpreting unknown frames.


## Implementation status and constraints

The STM32 source implements runtime 4x4/8x8 reconfiguration, unique-ID grid fragmentation, potentiometer-derived limit thresholds, PA4 DAC output, object clustering and persistent short-lived track association, position/velocity records, coordinate-format and coordinate-frame selection, mounting transforms, runtime Device ID assignment, flash-persistent settings, and FDCAN error-state reporting. The Java source reassembles unique-ID grid fragments and each object’s position, track metadata, and velocity into complete tracked-object records. Object angles currently rely on nominal 45-degree horizontal/vertical grid estimates and a 250 mm cluster continuity threshold; calibrate/tune these against the assembled sensor and real FRC scenes. Track IDs are heuristic and may swap/merge/split in crowded or low-resolution scenes. The target project has not been hardware-validated; verify FOV/angle calibration, flash-page behavior, actual FDCAN clock, bus timing, DAC scaling, pot calibration, and roboRIO interoperability before production use.

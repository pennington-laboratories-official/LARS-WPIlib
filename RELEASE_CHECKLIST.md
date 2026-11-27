# LARS WPILib 1.4.0 release checklist

1. Push the repository contents to the `main` branch.
2. Create and push the exact version tag:
   ```bash
   git tag v1.4.0
   git push origin v1.4.0
   ```
3. Open the repository on JitPack and request `v1.4.0` (JitPack builds the tagged source and publishes the Maven artifact).
4. Confirm the JitPack build succeeds and that the `v1.4.0` artifact and POM are available.
5. Test the vendor JSON URL in a clean WPILib 2026 robot project using **Manage Vendor Libraries → Install new libraries (online)**.
6. Run a Gradle build of that robot project.

Vendor JSON URL:

`https://raw.githubusercontent.com/Pennington-Laboratories-Official/LARS-WPILib/main/vendordeps/PenningtonLARS.json`

Expected Maven coordinates:

`com.github.Pennington-Laboratories-Official:LARS-WPILib:v1.4.0`

The source package is prepared for this release flow, but the JitPack artifact is not published until the Git tag is pushed and JitPack completes a successful build. Physical sensor/roboRIO validation is a separate hardware test.

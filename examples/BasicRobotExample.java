package frc.robot;

import com.penningtonlabs.lars.LARS;
import com.penningtonlabs.lars.LARS.Mode;
import edu.wpi.first.wpilibj.TimedRobot;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;

/**
 * Illustrative integration example. Copy the relevant parts into your robot project;
 * this file is not included in the library's main source set.
 */
public class BasicRobotExample extends TimedRobot {
    private final LARS frontSensor = new LARS(0);
    private double nextPollTime = 0.0;

    @Override
    public void robotInit() {
        frontSensor.setMode(Mode.FORWARD_SCAN);
        frontSensor.requestStatus();
    }

    @Override
    public void robotPeriodic() {
        frontSensor.periodic();

        if (Timer.getFPGATimestamp() >= nextPollTime) {
            frontSensor.requestDistance();
            nextPollTime = Timer.getFPGATimestamp() + 0.10;
        }

        if (frontSensor.hasMeasurement()) {
            SmartDashboard.putNumber("LARS/Distance mm",
                    frontSensor.getDistanceMillimeters());
        }
        SmartDashboard.putBoolean("LARS/Connected", frontSensor.isConnected());
        SmartDashboard.putBoolean("LARS/Sensor Ready", frontSensor.isSensorReady());
    }

    @Override
    public void close() {
        frontSensor.close();
    }
}

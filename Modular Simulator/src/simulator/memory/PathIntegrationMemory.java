package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

public class PathIntegrationMemory implements Memory {
    // Running displacement since the last time this avatar was confirmed at Home.
    private double dxSinceHome = 0.0;
    private double dySinceHome = 0.0;

    private boolean hasFoundHome = false;

    @Override
    public String getName() {
        return "PathIntegration";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        dxSinceHome += actualDx;
        dySinceHome += actualDy;
    }

    /** Called the moment the avatar is confirmed at Home. Reset the accumulator. */
    public void resetAtHome() {
        dxSinceHome = 0.0;
        dySinceHome = 0.0;
        hasFoundHome = true;
    }

    public double getVectorHomeX() { return -dxSinceHome; }
    public double getVectorHomeY() { return -dySinceHome; }
    public double getDistanceFromHome() { return Math.hypot(dxSinceHome, dySinceHome); }

    public double getPositionRelativeToHomeX() { return dxSinceHome; }
    public double getPositionRelativeToHomeY() { return dySinceHome; }

    public boolean hasFoundHome() { return hasFoundHome; }
}

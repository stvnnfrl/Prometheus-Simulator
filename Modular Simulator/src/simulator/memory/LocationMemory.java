package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

public class LocationMemory implements Memory {
    private double estimatedX, estimatedY; // (0,0) is the center of the robot
    private double min_x, max_x;
    private double min_y, max_y;

    public LocationMemory(int spawnCenterX, int spawnCenterY) {
        this.estimatedX = spawnCenterX;
        this.estimatedY = spawnCenterY;

        this.min_x = spawnCenterX;
        this.max_x = spawnCenterX;
        this.min_y = spawnCenterY;
        this.max_y = spawnCenterY;
    }

    @Override
    public String getName() {
        return "Location";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        estimatedX += actualDx;
        estimatedY += actualDy;

        min_x = Math.min(min_x, estimatedX);
        max_x = Math.max(estimatedX, max_x);

        min_y = Math.min(min_y, estimatedY);
        max_y = Math.max(estimatedY, max_y);
    }


    public double getEstimatedX() { return estimatedX; }
    public double getEstimatedY() { return estimatedY; }
    public double getEstimatedCenterX() { return (min_x + max_x) / 2.0; }
    public double getEstimatedCenterY() { return (min_y + max_y) / 2.0; }

    // to getters are used to decide if the map has been explored enough or not
    public double getExploredWidth()  { return max_x - min_x; }
    public double getExploredHeight() { return max_y - min_y; }
}

package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

public class LocationMemory implements Memory {
    private double estimated_x, estimated_y; // (0,0) is the center of the robot
    private double min_x = 0, max_x = 0;
    private double min_y = 0, max_y = 0;

    public LocationMemory(int spawnCenterX, int spawnCenterY) {
        this.estimated_x = spawnCenterX;
        this.estimated_y = spawnCenterY;
    }

    @Override
    public String getName() {
        return "Location";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        estimated_x += actualDx;
        estimated_y += actualDy;

        min_x = Math.min(min_x, estimated_x);
        max_x = Math.max(estimated_x, max_x);

        min_y = Math.min(min_y, estimated_y);
        max_y = Math.max(estimated_y, max_y);
    }


    public double getEstimatedX() { return estimated_x; }
    public double getEstimatedY() { return estimated_y; }
    public double getEstimatedCenterX() { return (min_x + max_x) / 2.0; }
    public double getEstimatedCenterY() { return (min_y + max_y) / 2.0; }

    // to getters are used to decide if the map has been explored enough or not
    public double getExploredWidth()  { return max_x - min_x; }
    public double getExploredHeight() { return max_y - min_y; }
}

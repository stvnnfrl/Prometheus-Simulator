package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

public interface Memory {
        String getName();

        /**
         * Builds belief state purely from data that already flowed downward
         * (SensorReading + actual post-collision displacement).
         *
         * For example:
         * Intended move: dx = 5, dy = 0
         * Wall blocks 2 units
         * Actual move: actualDx = 3, actualDy = 0
         */
        void update(Avatar self, SensorReading reading, double actualDx, double actualDy);
}

package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.MemoryManager;
import simulator.sensors.SensorReading;

import java.awt.Point;
import java.util.Random;

public class DriftRightStrategy implements MovementStrategy {
    @Override
    public Point computeDelta(Avatar avatar, SensorReading reading, MemoryManager memoryManager, Random rng) {
        int dx = 2 + rng.nextInt(3);
        int dy = rng.nextInt(7) - 3;
        return new Point(dx, dy);
    }
}

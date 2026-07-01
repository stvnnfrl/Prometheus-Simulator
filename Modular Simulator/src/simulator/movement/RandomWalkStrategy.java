package simulator.movement;


import simulator.avatars.Avatar;
import simulator.memory.MemoryManager;
import simulator.sensors.SensorReading;

import java.awt.*;
import java.util.Random;

public class RandomWalkStrategy implements MovementStrategy {
    @Override
    public Point computeDelta(Avatar avatar, SensorReading reading, MemoryManager memoryManager, Random rng) {
        int dx = rng.nextInt(11) - 5;
        int dy = rng.nextInt(11) - 5;
        return new Point(dx, dy);
    }
}

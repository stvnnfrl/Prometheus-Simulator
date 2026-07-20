package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.MemoryManager;
import simulator.sensors.SensorReading;

import java.awt.Point;
import java.util.Random;

public interface MovementStrategy {
    Point computeDelta(Avatar avatar, SensorReading reading, MemoryManager memoryManager, Random rng);
}

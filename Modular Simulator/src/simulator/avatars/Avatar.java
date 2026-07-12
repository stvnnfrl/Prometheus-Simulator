package simulator.avatars;

import simulator.movement.MovementStrategy;
import simulator.obstacles.Collectible;
import simulator.obstacles.Obstacle;
import simulator.sensors.Environment;
import simulator.sensors.Sensor;

import java.awt.*;
import java.util.*;
import java.util.List;


public interface Avatar {
    void step(Environment environment, Random rng);

    int getX();
    int getY();

    int getSize();
    int getRadius();
    void setStrategy(MovementStrategy strategy);
    MovementStrategy getStrategy();


    double getMass();
    double getIntendedDx();
    double getIntendedDy();

    Rectangle getBounds();

    void setPosition(int x, int y);

    void draw(Graphics g);

    boolean isCarryingItem();
    void pickUp(Collectible item);
    Collectible deposit();

    // <----------- Sensor methods ------------>
    float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y);


    // <----------- Debug-only ------------>
    // For SpatialMemoryViewer. Not for use by sensors/memory/strategies — agents must
    // keep perceiving only through their own SensorManager/MemoryManager.
    simulator.memory.SpatialMemory getSpatialMemoryDebugging();
}

package simulator.avatars;

import simulator.movement.MovementStrategy;
import simulator.obstacles.Collectible;
import simulator.sensors.Environment;
import simulator.memory.SpatialMemory;

import java.awt.*;
import java.util.*;

public interface Avatar {
    void step(Environment environment, Random rng);

    int getX();
    int getY();

    int getSize();
    int getRadius();
    double getFacingAngle();

    void setStrategy(MovementStrategy strategy);
    MovementStrategy getStrategy();

    double getMass();
    double getIntendedDx();
    double getIntendedDy();

    Rectangle getBounds();

    void setPosition(int x, int y);

    void draw(Graphics g);

    boolean wantsToCollect(Collectible item);
    boolean isCarryingItem();
    void pickUp(Collectible item);
    Collectible deposit();

    // <----------- Crate interaction ------------>
    CrateAction getCrateAction();
    void setCrateAction(CrateAction action);


    // <----------- Sensor methods ------------>
    float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y);


    // <----------- Debug-only ------------>
    // For SpatialMemoryViewer. Not for use by sensors/memory/strategies — agents must
    // keep perceiving only through their own SensorManager/MemoryManager.
    SpatialMemory getSpatialMemoryDebugging();
}

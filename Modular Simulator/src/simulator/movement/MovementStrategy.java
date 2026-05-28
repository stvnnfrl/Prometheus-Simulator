package simulator.movement;

import simulator.avatars.RobotAgent;
import simulator.obstacles.Obstacle;

import java.awt.Point;
import java.util.List;
import java.util.Random;

public interface MovementStrategy {
    String name();

    Point computeDelta(RobotAgent avatar,
                       int panelWidth,
                       int panelHeight,
                       List<Obstacle> obstacles,
                       Random rng);
}

package simulator.movement;

import simulator.avatars.RobotAgent;
import simulator.obstacles.Obstacle;

import java.awt.*;
import java.util.List;
import java.util.Random;

public class RandomWalkStrategy implements MovementStrategy {
    @Override public String name() { return "Random Walk"; }

    @Override
    public Point computeDelta(RobotAgent avatar, int panelWidth, int panelHeight,
                              List<Obstacle> obstacles, Random rng) {
        int dx = rng.nextInt(11) - 5;
        int dy = rng.nextInt(11) - 5;
        return new Point(dx, dy);
    }

    @Override public String toString() { return name(); }
}

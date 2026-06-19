package simulator.avatars;

import simulator.movement.MovementStrategy;
import simulator.obstacles.Collectible;
import simulator.obstacles.Obstacle;

import java.awt.*;
import java.util.*;
import java.util.List;


public interface Avatar {
    void step(
            MovementStrategy strategy,
            int panelWidth,
            int panelHeight,
            List<Obstacle> obstacles,
            List<Avatar> allAvatars,
            Random rng
    );

    int getX();
    int getY();

    int getSize();
    int getRadius();

    double getMass();
    double getLastDeltaX();
    double getLastDeltaY();

    Rectangle getBounds();

    void setPosition(int x, int y);

    void draw(Graphics g);

    boolean isCarryingItem();
    void pickUp(Collectible item);
    Collectible deposit();
}

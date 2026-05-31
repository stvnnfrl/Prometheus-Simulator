package simulator.avatars;

import simulator.movement.MovementStrategy;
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
            Avatar[] allAvatars,
            int selfIndex,
            Random rng
    );

    int getX();
    int getY();

    int getSize();
    int getRadius();

    Rectangle getBounds();

    void setPosition(int x, int y);

    void draw(Graphics g);
}

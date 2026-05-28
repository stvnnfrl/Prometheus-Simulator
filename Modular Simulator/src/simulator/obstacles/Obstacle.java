package simulator.obstacles;

import simulator.avatars.RobotAgent;

import java.awt.*;
import java.util.List;

public interface Obstacle {
    void update(int panelWidth, int panelHeight, List<RobotAgent> avatars);
    Rectangle getBounds();
    void draw(Graphics g);
}

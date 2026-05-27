package simulator.obstacles;

import simulator.avatars.Avatar;

import java.awt.*;
import java.util.List;

public interface Obstacle {
    void update(int panelWidth, int panelHeight, List<Avatar> avatars);
    Rectangle getBounds();
    void draw(Graphics g);
}

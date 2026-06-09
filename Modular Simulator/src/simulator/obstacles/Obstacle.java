package simulator.obstacles;

import simulator.avatars.Avatar;

import java.awt.*;
import java.util.List;

public interface Obstacle {
    void update(int panelWidth, int panelHeight, List<Avatar> avatars);

    Rectangle getCollisionBounds();
    Rectangle getPlacementBounds();

    void draw(Graphics g);
    void drawPreview(Graphics2D g2d, boolean valid);

    void setPosition(int x, int y);
}

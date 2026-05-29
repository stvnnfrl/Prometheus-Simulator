package simulator.obstacles;

import simulator.avatars.RobotAgent;

import java.awt.*;
import java.util.List;

public class StaticRectObstacle implements Obstacle {
    protected int x, y, w, h;
    protected final Color color;

    public StaticRectObstacle(int x, int y, int w, int h, Color color) {
        this.x = x; this.y = y; this.w = w; this.h = h;
        this.color = color != null ? color : Color.GRAY;
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<RobotAgent> avatars) {
        // Static: no movement
    }

    @Override
    public Rectangle getBounds() { return new Rectangle(x, y, w, h); }

    @Override
    public void draw(Graphics g) {
        g.setColor(color);
        g.fillRect(x, y, w, h);
    }

    public void setH(int new_h) { this.h = new_h; }
    public void setW(int new_w) { this.w = new_w; }

    public void setX(int new_x) { this.x = new_x; }
    public void setY(int new_y) { this.y = new_y; }
}

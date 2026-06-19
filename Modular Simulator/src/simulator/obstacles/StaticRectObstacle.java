package simulator.obstacles;

import simulator.avatars.Avatar;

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
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        // Static: no movement
    }

    @Override
    public Rectangle getCollisionBounds() { return new Rectangle(x, y, w, h); }

    @Override
    public Rectangle getPlacementBounds() { return new Rectangle(x, y, w, h); }

    @Override
    public void draw(Graphics g) {
        g.setColor(color);
        g.fillRect(x, y, w, h);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, w, h);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, w, h);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }
}

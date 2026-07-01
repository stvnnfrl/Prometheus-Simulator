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

    // <-------------------- Sensor methods ----------------------->
    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        double x_min = x;
        double x_max = x + w;
        double y_min = y;
        double y_max = y + w;

        double tx1, tx2;

        if (Math.abs(direction_x) < 1e-9) {
            tx1 = Double.NEGATIVE_INFINITY;
            tx2 = Double.POSITIVE_INFINITY;
        } else {
            tx1 = (x_min - origin_x) / direction_x;
            tx2 = (x_max - origin_x) / direction_x;
        }

        double ty1, ty2;

        if (Math.abs(direction_y) < 1e-9) {
            ty1 = Double.NEGATIVE_INFINITY;
            ty2 = Double.POSITIVE_INFINITY;
        } else {
            ty1 = (y_min - origin_y) / direction_y;
            ty2 = (y_max - origin_y) / direction_y;
        }

        double t_enter_x = Math.min(tx1, tx2);
        double t_exit_x  = Math.max(tx1, tx2);

        double t_enter_y = Math.min(ty1, ty2);
        double t_exit_y  = Math.max(ty1, ty2);

        double t_enter = Math.max(t_enter_x, t_enter_y);
        double t_exit  = Math.min(t_exit_x,  t_exit_y);

        if (t_exit < 0 || t_enter > t_exit) {
            return -1;
        }

        if (t_enter < 0) return (float) t_exit;

        return (float) t_enter;
    }
}

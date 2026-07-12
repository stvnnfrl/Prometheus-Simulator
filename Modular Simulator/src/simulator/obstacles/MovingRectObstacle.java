package simulator.obstacles;

import simulator.avatars.Avatar;
import simulator.avatars.RobotAgent;

import java.awt.*;
import java.util.List;

public class MovingRectObstacle implements Obstacle {
    private int x, y, w, h;
    private int vx, vy;
    private final Color color;

    public MovingRectObstacle(int x, int y, int w, int h, int vx, int vy, Color color) {
        this.x = x; this.y = y; this.w = w; this.h = h;
        this.vx = vx; this.vy = vy;
        this.color = color != null ? color : new Color(200, 160, 160);
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        int remainingX = vx;
        int remainingY = vy;
        int guard = 0;
        while ((remainingX != 0 || remainingY != 0) && guard++ < 1000) {
            if (remainingX != 0) {
                int stepX = Integer.signum(remainingX);
                int nx = x + stepX;
                if (nx < 0 || nx + w > panelWidth) {
                    vx = -vx;
                    remainingX = 0;
                } else {
                    Rectangle next = new Rectangle(nx, y, w, h);
                    if (!intersectsAnyAvatar(next, avatars)) {
                        x = nx;
                        remainingX -= stepX;
                    } else {
                        vx = -vx;
                        remainingX = 0;
                    }
                }
            }
            if (remainingY != 0) {
                int stepY = Integer.signum(remainingY);
                int ny = y + stepY;
                if (ny < 0 || ny + h > panelHeight) {
                    vy = -vy;
                    remainingY = 0;
                } else {
                    Rectangle next = new Rectangle(x, ny, w, h);
                    if (!intersectsAnyAvatar(next, avatars)) {
                        y = ny;
                        remainingY -= stepY;
                    } else {
                        vy = -vy;
                        remainingY = 0;
                    }
                }
            }
        }
    }

    private boolean intersectsAnyAvatar(Rectangle r, List<Avatar> avatars) {
        for (Avatar a : avatars) {
            if (r.intersects(a.getBounds())) return true;
        }
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() { return new Rectangle(x, y, w, h); }

    @Override
    public Rectangle getPlacementBounds() { return new Rectangle(x, y, w, h); }

    @Override
    public void draw(Graphics g) {
        g.setColor(color);
        g.fillRect(x, y, w, h);
        g.setColor(Color.DARK_GRAY);
        g.drawRect(x, y, w, h);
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
        double y_max = y + h;

        double t_enter_x = Double.NEGATIVE_INFINITY;
        double t_exit_x  = Double.POSITIVE_INFINITY;

        if (Math.abs(direction_x) < 1e-9) {
            if (origin_x < x_min || origin_x > x_max) {
                return -1;
            }
        } else {
            double tx1 = (x_min - origin_x) / direction_x;
            double tx2 = (x_max - origin_x) / direction_x;
            t_enter_x = Math.min(tx1, tx2);
            t_exit_x  = Math.max(tx1, tx2);
        }

        double t_enter_y = Double.NEGATIVE_INFINITY;
        double t_exit_y  = Double.POSITIVE_INFINITY;

        if (Math.abs(direction_y) < 1e-9) {
            if (origin_y < y_min || origin_y > y_max) {
                return -1;
            }
        } else {
            double ty1 = (y_min - origin_y) / direction_y;
            double ty2 = (y_max - origin_y) / direction_y;
            t_enter_y = Math.min(ty1, ty2);
            t_exit_y  = Math.max(ty1, ty2);
        }

        double t_enter = Math.max(t_enter_x, t_enter_y);
        double t_exit  = Math.min(t_exit_x,  t_exit_y);

        if (t_exit < 0 || t_enter > t_exit) {
            return -1;
        }

        if (t_enter < 0) return (float) t_exit;

        return (float) t_enter;
    }
}

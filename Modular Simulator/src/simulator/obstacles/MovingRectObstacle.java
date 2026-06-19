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
}

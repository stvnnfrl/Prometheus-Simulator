package simulator.avatars;

import simulator.movement.*;
import simulator.obstacles.*;

import java.awt.*;
import java.util.List;
import java.util.Random;

public class Avatar {
    private int x, y, size;
    private final Color color;

    public Avatar(int x, int y, int size) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.color = new Color(100 + (int)(Math.random() * 156),
                               100 + (int)(Math.random() * 156),
                               100 + (int)(Math.random() * 156));
    }

    public int getX()    { return x; }
    public int getY()    { return y; }
    public int getSize() { return size; }

    public void setPosition(int nx, int ny) { this.x = nx; this.y = ny; }

    public Rectangle getBounds() { return new Rectangle(x, y, size, size); }

    public void step(MovementStrategy strategy,
                     int panelWidth,
                     int panelHeight,
                     List<Obstacle> obstacles,
                     Avatar[] allAvatars,
                     int selfIndex,
                     Random rng) {
        if (strategy == null) return;

        Point d = strategy.computeDelta(this, panelWidth, panelHeight, obstacles, rng);
        int dx = d.x, dy = d.y;

        int remainingX = dx;
        int remainingY = dy;

        while (remainingX != 0 || remainingY != 0) {
            int stepX = Integer.signum(remainingX);
            int stepY = Integer.signum(remainingY);

            if (remainingX != 0) {
                int nx = clamp(x + stepX, 0, panelWidth - size);
                Rectangle r = new Rectangle(nx, y, size, size);
                if (!collides(r, obstacles) && !collidesAvatars(r, allAvatars, selfIndex)) {
                    x = nx;
                    remainingX -= stepX;
                } else {
                    remainingX = 0;
                }
            }

            if (remainingY != 0) {
                int ny = clamp(y + stepY, 0, panelHeight - size);
                Rectangle r = new Rectangle(x, ny, size, size);
                if (!collides(r, obstacles) && !collidesAvatars(r, allAvatars, selfIndex)) {
                    y = ny;
                    remainingY -= stepY;
                } else {
                    remainingY = 0;
                }
            }

            if (Math.abs(remainingX) + Math.abs(remainingY) > 1000) break;
        }
    }

    private boolean collides(Rectangle r, List<Obstacle> obstacles) {
        for (Obstacle o : obstacles) {
            if (o.getBounds().intersects(r)) return true;
        }
        return false;
    }

    private boolean collidesAvatars(Rectangle r, Avatar[] all, int selfIndex) {
        for (int i = 0; i < all.length; i++) {
            if (i == selfIndex) continue;
            if (all[i].getBounds().intersects(r)) return true;
        }
        return false;
    }

    private int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public void draw(Graphics g) {
        g.setColor(color);
        g.fillOval(x, y, size, size);
    }
}

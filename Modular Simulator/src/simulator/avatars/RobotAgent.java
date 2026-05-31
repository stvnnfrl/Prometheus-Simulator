package simulator.avatars;

import simulator.movement.*;
import simulator.obstacles.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public class RobotAgent implements Avatar {
    private int x, y, size;
    private final int radius;
    private final Image sprite;

    public RobotAgent (int x, int y, int size, String imagePath) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.radius = size / 2;
        this.sprite = new ImageIcon(
                Objects.requireNonNull(getClass().getResource(imagePath))
        ).getImage();
    }

    public int getX()    { return x; }
    public int getY()    { return y; }
    public int getSize() { return size; }
    public int getRadius() {return radius; }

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
        int dx = d.x;
        int dy = d.y;

        int remainingX = dx;
        int remainingY = dy;

        while (remainingX != 0 || remainingY != 0) {
            int stepX = Integer.signum(remainingX);
            int stepY = Integer.signum(remainingY);

            if (remainingX != 0) {
                int nx = clamp(x + stepX, 0, panelWidth - size);


                if (!collides(nx, y, obstacles, allAvatars, selfIndex)) {
                    x = nx;
                    remainingX -= stepX;
                } else {
                    remainingX = 0;
                }
            }

            if (remainingY != 0) {
                int ny = clamp(y + stepY, 0, panelHeight - size);

                if (!collides(x, ny, obstacles, allAvatars, selfIndex)) {
                    y = ny;
                    remainingY -= stepY;
                } else {
                    remainingY = 0;
                }
            }

            if (Math.abs(remainingX) + Math.abs(remainingY) > 1000) break;
        }
    }

    private boolean collides(int nx, int ny, List<Obstacle> obstacles, Avatar[] agents, int selfIndex) {
        int cx = nx + radius;
        int cy = ny + radius;

        // Obstacle collision (rectangle vs circle)
        for (Obstacle o : obstacles) {
            Rectangle r = o.getBounds();
            double rw = r.width;
            double rh = r.height;
            double rx = r.x;
            double ry = r.y;

            // Find the closest point from rectangle to circle center
            double closestX = Math.max(rx, Math.min(cx, rx + rw));
            double closestY = Math.max(ry, Math.min(cy, ry + rh));

            // Find distance from center to that point
            double dx = cx - closestX;
            double dy = cy - closestY;

            // Collision test
            if (dx * dx + dy * dy <= radius * radius) {
                return true;
            }
        }

        // Avatar collision (circle vs circle)
        for (int i = 0; i < agents.length; i++) {
            if (i == selfIndex) continue;

            int ox = agents[i].getX() + agents[i].getRadius();
            int oy = agents[i].getY() + agents[i].getRadius();
            int oRadius = agents[i].getRadius();

            double dx = cx - ox;
            double dy = cy - oy;

            if (dx * dx + dy * dy <= (radius + oRadius) * (radius + oRadius)) {
                return true;
            }
        }

        return false;
    }

    private int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public void draw(Graphics g) {
        g.drawImage(sprite, x, y, size, size, null);
    }
}

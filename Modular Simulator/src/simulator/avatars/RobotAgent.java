package simulator.avatars;

import simulator.movement.*;
import simulator.obstacles.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public class RobotAgent implements Avatar {

    // Rendered shape: square
    // Collision shape: circle
    private int x;
    private int y;
    private final int size;
    private final int radius;

    private final double mass = 1.0;
    private double lastDeltaX = 0;
    private double lastDeltaY = 0;

    private final Image spriteIdle;
    private final Image spriteCarrying;

    private Collectible carriedItem;

    public RobotAgent (int x, int y, int size) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.radius = size / 2;
        this.spriteIdle = new ImageIcon(Objects.requireNonNull(getClass().getResource("/RobotAgent.png"))).getImage();
        this.spriteCarrying = new ImageIcon(Objects.requireNonNull(getClass().getResource("/RobotAgentCarrying.png"))).getImage();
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
                     List<Avatar> allAvatars,
                     Random rng) {
        if (strategy == null) return;

        Point d = strategy.computeDelta(this, panelWidth, panelHeight, obstacles, rng);
        int dx = d.x;
        int dy = d.y;

        lastDeltaX = dx;
        lastDeltaY = dy;

        int remainingX = dx;
        int remainingY = dy;

        while (remainingX != 0 || remainingY != 0) {
            int stepX = Integer.signum(remainingX);
            int stepY = Integer.signum(remainingY);

            if (remainingX != 0) {
                int nx = clamp(x + stepX, 0, panelWidth - size);


                if (!collides(nx, y, obstacles, allAvatars, stepX, 0, panelWidth, panelHeight)) {
                    x = nx;
                    remainingX -= stepX;
                } else {
                    remainingX = 0;
                }
            }

            if (remainingY != 0) {
                int ny = clamp(y + stepY, 0, panelHeight - size);

                if (!collides(x, ny, obstacles, allAvatars, 0, stepY, panelWidth, panelHeight)) {
                    y = ny;
                    remainingY -= stepY;
                } else {
                    remainingY = 0;
                }
            }

            if (Math.abs(remainingX) + Math.abs(remainingY) > 1000) break;
        }
    }


    private boolean collides(int nx, int ny, List<Obstacle> obstacles, List<Avatar> agents,
                             int stepX, int stepY, int panelWidth, int panelHeight) {
        int cx = nx + radius;
        int cy = ny + radius;

        // Obstacle collision (rectangle vs circle)
        for (Obstacle o : obstacles) {
            if (o instanceof Crate crate) {
                Crate.CollisionInfo info = crate.checkAvatarCollision(cx, cy, radius);
                if (info == null) continue;

                boolean moved = crate.pushBy(stepX, stepY, info.contactX(), info.contactY(), obstacles, panelWidth, panelHeight, getMass());

                if (!moved) return true;

                if (crate.checkAvatarCollision(cx, cy, radius) != null) {
                    return true;
                }

                continue;
            }


            if (!o.blocksAvatarMovement()) continue;


            Rectangle r = o.getCollisionBounds();
            if (r.isEmpty()) continue;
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
        for (Avatar a : agents) {
            if (a == this) continue;

            int oRadius = a.getRadius();
            int ox = a.getX() + oRadius;
            int oy = a.getY() + oRadius;

            double dx = cx - ox;
            double dy = cy - oy;

            if (dx * dx + dy * dy < (radius + oRadius) * (radius + oRadius)) {
                return true;
            }
        }

        return false;
    }

    private int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public void draw(Graphics g) {
        Image current = isCarryingItem() ? spriteCarrying : spriteIdle;
        g.drawImage(current, x, y, size, size, null);
    }

    // <----------------------- Item methods ---------------------------->
    @Override
    public boolean isCarryingItem() {
        return carriedItem != null;
    }

    @Override
    public void pickUp(Collectible item) {
        this.carriedItem = item;
    }

    @Override
    public Collectible deposit() {
        Collectible item = this.carriedItem;
        this.carriedItem = null;
        return item;
    }

    // <---------- Method for Crate ----------->
    @Override
    public double getMass() {
        return this.mass;
    }

    @Override
    public double getLastDeltaX() {
        return lastDeltaX;
    }

    @Override
    public double getLastDeltaY() {
        return lastDeltaY;
    }
}

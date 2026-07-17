package simulator.avatars;

import simulator.memory.*;
import simulator.movement.*;
import simulator.obstacles.*;
import simulator.sensors.*;

import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

public class RobotAgent implements Avatar {
    // Rendered shape: square
    // Collision shape: circle
    private int x;
    private int y;
    private final int size;
    private final int radius;

    private MovementStrategy strategy;

    private final double mass = 1.0;
    private double intendedDx = 0;
    private double intendedDy = 0;

    private final Image spriteIdle;
    private final Image spriteCarrying;

    private Collectible carriedItem;

    private final SensorManager sensorManager = new SensorManager();
    private SensorReading lastReading;

    private final MemoryManager memoryManager = new MemoryManager();

    private final int debugId = System.identityHashCode(this); // <-------------------------------------------------------- TEMP
    private static int STEP_CALL_COUNT = 0;  // <---------------------------------------------------------------------------- TEMP

    public RobotAgent (int x, int y, int size) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.radius = size / 2;
        this.spriteIdle = new ImageIcon(Objects.requireNonNull(getClass().getResource("/RobotAgent.png"))).getImage();
        this.spriteCarrying = new ImageIcon(Objects.requireNonNull(getClass().getResource("/RobotAgentCarrying.png"))).getImage();

        // add sensors
        sensorManager.add(new LiDARSensor(8, 120));

        // add memory
        memoryManager.add(new LocationMemory(x + radius, y + radius));
        //memoryManager.add(new HistoryMemory(20));
        memoryManager.add(new SpatialMemory(5, radius, x + radius, y + radius));
    }

    public int getX()    { return x; }
    public int getY()    { return y; }
    public int getSize() { return size; }
    public int getRadius() {return radius; }

    public void setPosition(int nx, int ny) { this.x = nx; this.y = ny; }

    public Rectangle getBounds() { return new Rectangle(x, y, size, size); }

    public void step(Environment env, Random rng) {
        if (strategy == null) return;

        STEP_CALL_COUNT++; // <------------------------------------------------------------------------------------------------ TEMP
        System.out.println("RobotAgent.step CALL #" + STEP_CALL_COUNT);
        System.out.printf("SELF id=%d x=%d y=%d cx=%d cy=%d%n", debugId, x, y, x + radius, y + radius); // TEMP

        int cx = x + radius;
        int cy = y + radius;

        int startX = x;
        int startY = y;

        // 1. Sensing phase
        lastReading = sensorManager.scan(this, env);

        // 2. Decision phase
        Point d = strategy.computeDelta(this, lastReading, memoryManager, rng);
        int dx = d.x;
        int dy = d.y;

        intendedDx = dx;
        intendedDy = dy;
        
        // 3. Movement phase (still uses env for collision)
        int remainingX = dx, remainingY = dy;

        List<Obstacle> obstacles = env.getObstaclesNear(cx, cy, this.radius * 3);
        List<Avatar> avatars = env.getAvatarsNear(cx, cy, 120);

        int panelWidth = env.getCanvasWidth();
        int panelHeight = env.getCanvasHeight();

        while (remainingX != 0 || remainingY != 0) {

            int stepX = Integer.signum(remainingX);
            int stepY = Integer.signum(remainingY);

            if (remainingX != 0) {
                int nx = clamp(x + stepX, 0, panelWidth - size);

                if (!collides(nx, y, obstacles, avatars,
                    stepX, 0, panelWidth, panelHeight)) {
                    x = nx;
                    remainingX -= stepX;
                } else {
                    remainingX = 0;
                }
            }

            if (remainingY != 0) {
                int ny = clamp(y + stepY, 0, panelHeight - size);

                if (!collides(x, ny, obstacles, avatars,
                    0, stepY, panelWidth, panelHeight)) {
                    y = ny;
                    remainingY -= stepY;
                } else {
                    remainingY = 0;
                }
            }

            if (Math.abs(remainingX) + Math.abs(remainingY) > 1000) break;
        }

        // Real displacement, post-collision
        double actualDx = x - startX;  
        double actualDy = y - startY;
        memoryManager.update(this, lastReading, actualDx, actualDy);
    }


    private boolean collides(int nx, int ny, List<Obstacle> obstacles, List<Avatar> agents,
                             int stepX, int stepY, int panelWidth, int panelHeight) {
        int cx = nx + radius;
        int cy = ny + radius;

        for (Obstacle o : obstacles) {

            // Crate collision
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

            // Skip all collectibles
            if (!o.blocksAvatarMovement()) continue;

            // Rectangle vs circle
            Rectangle r = o.getCollisionBounds();
            if (r.isEmpty()) continue;
            double rw = r.width;
            double rh = r.height;
            double rx = r.x;
            double ry = r.y;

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

    @Override
    public void setStrategy(MovementStrategy strategy) {
        this.strategy = strategy;
    }

    @Override
    public MovementStrategy getStrategy() { return strategy; }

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

    // <---------------------- Crate methods ----------------------->
    @Override
    public double getMass() {
        return this.mass;
    }

    @Override
    public double getIntendedDx() {
        return intendedDx;
    }

    @Override
    public double getIntendedDy() {
        return intendedDy;
    }

    // <-------------------- Sensor methods ----------------------->
    @Override
    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        float cx = x + radius;
        float cy = y + radius;
        float r = radius;

        // vector from ray origin to circle center
        float lx = cx - origin_x;
        float ly = cy - origin_y;

        // projection of L onto ray direction
        float time_to_closest_approach = lx * direction_x + ly * direction_y;

        // distance^2 from circle center to ray
        //    |L|² = |parallel|² + |perpendicular|²
        // => |perpendicular|² = |L|² - |parallel|²
        float perpendicular_squared = (lx * lx + ly * ly) - time_to_closest_approach * time_to_closest_approach;

        // no hit
        if (perpendicular_squared > r * r) return -1;

        // half chord distance
        float time_half_chord = (float) Math.sqrt(r * r - perpendicular_squared);

        // entry intersection
        float t0 = time_to_closest_approach - time_half_chord;
        float t1 = time_to_closest_approach + time_half_chord;

        // first valid hit
        float t = (t0 >= 0) ? t0 : t1;

        // ray points away from the circle (both intersection are behind the ray origin)
        if (t < 0) return -1;

        return t;
    }


    // <-------------------- Debugging purposes ----------------------->
    @Override
    public SpatialMemory getSpatialMemoryDebugging() {
        return memoryManager.get(SpatialMemory.class);
    }
}

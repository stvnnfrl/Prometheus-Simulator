package simulator.avatars;

import simulator.memory.*;
import simulator.movement.*;
import simulator.obstacles.*;
import simulator.pheromone.PheromoneEmitting;
import simulator.sensors.*;
import simulator.sensors.mechanoreception.Mandibles;
import simulator.sensors.smell.Antennae;
import simulator.sensors.sight.Eyes;
import simulator.sensors.touch.Tarsi;

import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;

public class AntAgent implements Avatar {
    // Rendered shape: square
    // Collision shape: circle
    private int x;
    private int y;
    private final int size;
    private final int radius;
    private double facingAngle = 0;

    private MovementStrategy strategy;

    private final double mass = 1.0;
    private double intendedDx = 0;
    private double intendedDy = 0;

    private final Image spriteIdle;
    private final Image spriteCarrying;

    private boolean collectsBattery = false;
    private Collectible carriedItem;

    private CrateAction crateAction = CrateAction.PUSH;
    private static final double GRIP_MARGIN = 10.0; // Extra reach (in px) beyond the body radius

    // Fractional movement debt while moving with a gripped crate, one per axis. For example:
    // Tick 1: +0.3 → carry = 0.3
    // Tick 2: +0.3 → carry = 0.6
    // Tick 3: +0.3 → carry = 0.9
    // Tick 4: +0.3 → carry = 1.2 → move 1 pixel, carry = 0.2
    // This preserves the average speed.
    private double retreatCarryX = 0.0;
    private double retreatCarryY = 0.0;

    private final SensorManager sensorManager = new SensorManager();
    private SensorReading lastReading;

    private final MemoryManager memoryManager = new MemoryManager();

    public AntAgent (int x, int y, int size) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.radius = size / 2;
        this.spriteIdle = new ImageIcon(Objects.requireNonNull(getClass().getResource("/AntAgent.png"))).getImage();
        this.spriteCarrying = new ImageIcon(Objects.requireNonNull(getClass().getResource("/AntAgentCarrying.png"))).getImage();

        // add sensors
        sensorManager.add(new Eyes(8, 75, 45));
        sensorManager.add(new Antennae(20));
        sensorManager.add(new Tarsi());
        sensorManager.add(new Mandibles());

        // add memory
        memoryManager.add(new PathIntegrationMemory());
        memoryManager.add(new CrateResistanceMemory());
    }

    public int getX()    { return x; }
    public int getY()    { return y; }
    public int getSize() { return size; }
    public int getRadius() {return radius; }
    public double getFacingAngle() { return facingAngle; }

    public void setPosition(int nx, int ny) { this.x = nx; this.y = ny; }

    public Rectangle getBounds() { return new Rectangle(x, y, size, size); }

    public void step(Environment env, Random rng) {
        if (strategy == null) return;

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

        if (dx != 0 || dy != 0) {
            facingAngle = Math.atan2(dy, dx);
        }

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

                if (!collides(nx, y, obstacles, avatars, stepX, 0, panelWidth, panelHeight)) {
                    boolean applyStep = true;
                    Grip grip = findGrip(x, y, obstacles);

                    if (grip != null && isRetreatingFromCrate(stepX, 0, grip.info())) {
                        retreatCarryX += retreatSpeedFactor(grip.crate());

                        if (retreatCarryX >= 1.0) {
                            retreatCarryX -= 1.0;
                            grip.crate().pullBy(stepX, 0, grip.info().contactX(), grip.info().contactY(),
                                obstacles, avatars, this, panelWidth, panelHeight);
                        } else {
                            applyStep = false; // effort strained against the crate instead of moving
                        }
                    }

                    if (applyStep) x = nx;
                    remainingX -= stepX;
                } else {
                    remainingX = 0;
                }
            }

            if (remainingY != 0) {
                int ny = clamp(y + stepY, 0, panelHeight - size);

                if (!collides(x, ny, obstacles, avatars, 0, stepY, panelWidth, panelHeight)) {
                    boolean applyStep = true;
                    Grip grip = findGrip(x, y, obstacles);

                    if (grip != null && isRetreatingFromCrate(0, stepY, grip.info())) {
                        retreatCarryY += retreatSpeedFactor(grip.crate());

                        if (retreatCarryY >= 1.0) {
                            retreatCarryY -= 1.0;
                            grip.crate().pullBy(0, stepY, grip.info().contactX(), grip.info().contactY(),
                                obstacles, avatars, this, panelWidth, panelHeight);
                        } else {
                            applyStep = false;
                        }
                    }

                    if (applyStep) y = ny;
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

        // 4. After movement, deposit pheromone
        if (strategy instanceof PheromoneEmitting emitting) {
            PheromoneEmitting.PheromoneDeposit deposit = emitting.pendingDeposit();
            if (deposit != null) {
                double intendedDist = Math.hypot(intendedDx, intendedDy);
                double actualDist = Math.hypot(actualDx, actualDy);
                double progressFraction = intendedDist > 1e-6
                    ? Math.min(1.0, actualDist/ intendedDist)
                    : 0.0;

                if (progressFraction > 0.0) {
                    env.depositPheromone(deposit.type(), x + radius, y + radius,
                        deposit.amount() * progressFraction);
                }
            }
        }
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

                if (crateAction == CrateAction.MOVE || crateAction == CrateAction.PULL) return true;

                crate.pushBy(stepX, stepY, info.contactX(), info.contactY(), obstacles, agents,
                    this, panelWidth, panelHeight, mass);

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
        Graphics2D g2 = (Graphics2D) g.create();
        g2.rotate(facingAngle, x + size / 2.0, y + size / 2.0);
        g2.drawImage(current, x, y, size, size, null);
        g2.dispose();
    }

    @Override
    public void setStrategy(MovementStrategy strategy) {
        this.strategy = strategy;
    }

    @Override
    public MovementStrategy getStrategy() { return strategy; }

    // <----------------------- Item methods ---------------------------->
    @Override
    public boolean wantsToCollect(Collectible item) {
        if (item instanceof Battery) return collectsBattery;
        return true;
    }

    public boolean isCollectingBatteries() { return collectsBattery; }
    public void setCollectsBatteries(boolean value) { this.collectsBattery = value; }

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

    @Override
    public CrateAction getCrateAction() {
        return crateAction;
    }

    @Override
    public void setCrateAction(CrateAction action) {
        this.crateAction = action;
    }


    // <--------------------- PULL methods ------------------------->
    private record Grip(Crate crate, Crate.CollisionInfo info) {}

    // This method is checked every substep from the CURRENT (pre-move) position
    private Grip findGrip(int curX, int curY, List<Obstacle> obstacles) {
        if (crateAction != CrateAction.PULL) return null;

        int cx = curX + radius;
        int cy = curY + radius;

        for (Obstacle o: obstacles) {
            if (o instanceof Crate crate) {
                Crate.CollisionInfo info = crate.checkAvatarCollision(cx, cy, radius + GRIP_MARGIN);
                if (info != null) return new Grip(crate, info);
            }
        }

        return null;
    }

    /**
     * True if this step moves the avatar further along the crate's outward normal.
     * (away from the crate rather than into or alongside it).
     */
    private boolean isRetreatingFromCrate(int stepX, int stepY, Crate.CollisionInfo info) {
        return stepX * info.normalX() + stepY * info.normalY() > 0;
    }

    private double retreatSpeedFactor(Crate crate) {
        return getMass() / (getMass() + crate.getMass());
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

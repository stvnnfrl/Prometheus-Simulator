package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.Objects;

public class Crate implements Collectible {
    private final Image sprite;

    private double x, y; // Unlike other obstacles, (x, y) = crate's center
    public static final int CRATE_SIZE = 80;

    private double angle = 0;
    private final double mass = 4.0;
    private final double inertia = (1.0 / 6.0) * mass * CRATE_SIZE * CRATE_SIZE;

    private static final double TORQUE_SCALE = 0.2;

    private boolean isCollected = false; // controls draw/update visibility
    private boolean delivered = false;   // controls isFullyCollected (removal from list)
    private int pendingProgress = 0;

    public record CollisionInfo(double contactX, double contactY, double penetration, double normalX, double normalY) {}

    public Crate(int x, int y) {
        this.x = x;
        this.y = y;
        this.sprite = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Crate.png"))).getImage();
    }

    // <----------------- Circle vs rotated box (change of coordinate) ----------------->
    public CollisionInfo checkAvatarCollision(double cx, double cy, double radius) {
        // Box rotated by angle degrees
        double cos = Math.cos(-angle);
        double sin = Math.sin(-angle);
        double dx = cx - x;
        double dy = cy - y;
        double localX = dx * cos - dy * sin;
        double localY = dx * sin + dy * cos;

        // Find the closest point of the square from the circle's center
        double half = CRATE_SIZE / 2.0;
        double closestX = Math.max(-half, Math.min(localX, half));
        double closestY = Math.max(-half, Math.min(localY, half));

        double distX = localX - closestX;
        double distY = localY - closestY;
        double distSq = distX * distX + distY * distY;

        if (distSq > radius * radius) return null;

        double cosBack = Math.cos(angle);
        double sinBack = Math.sin(angle);
        double worldClosestX = closestX * cosBack - closestY * sinBack + x;
        double worldClosestY = closestX * sinBack + closestY * cosBack + y;

        double dist = Math.sqrt(distSq);
        double penetration = radius - dist;

        double normalX, normalY;
        if (dist > 1e-6) {
            normalX = (cx - worldClosestX) / dist;
            normalY = (cy - worldClosestY) / dist;
        } else {
            normalX = 0;
            normalY = -1;
        }

        return new CollisionInfo(worldClosestX, worldClosestY, penetration, normalX, normalY);
    }

    // <----------------------- Push + torque response ---------------------------->
    public void pushBy(double dx, double dy, double contactX, double contactY,
                       List<Obstacle> obstacles, List<Avatar> avatars, Avatar pusher,
                       int panelW, int panelH, double avatarMass) {
        double massShare = avatarMass / (avatarMass + mass);
        applyForce(dx * massShare, dy * massShare, contactX, contactY, obstacles, avatars, pusher, panelW, panelH);
    }

    /**
     * Avatar calls this function to pull a Crate. pullBy() ignores the return value.
     * A stuck crate just doesn't follow that tick, it doesn't anchor the avatar in place.
     */
    public void pullBy(double dx, double dy, double contactX, double contactY,
                       List<Obstacle> obstacles, List<Avatar> avatars, Avatar puller,
                       int panelW, int panelH) {
        applyForce(dx, dy, contactX, contactY, obstacles, avatars, puller, panelW, panelH);
    }

    private void applyForce(double dx, double dy, double contactX, double contactY,
                            List<Obstacle> obstacles, List<Avatar> avatars, Avatar excludeAvatar,
                            int panelW, int panelH) {
        if (dx == 0 && dy == 0) return;

        // r = vector from crate center to collision point.
        double rx = contactX - x;
        double ry = contactY - y;

        x += dx;
        y += dy;

        double torque = rx * dy - ry * dx;
        angle += (torque / inertia) * TORQUE_SCALE;

        // should never put the crate through a wall, another solid obstacle, or another avatar
        resolveObstacleCollisions(obstacles, avatars, excludeAvatar, panelW, panelH);

    }

    // <-------------------- Separating-Axis Theorem for obstacles collision --------------------->

    // Returns the 4 corners of the crate in world space, accounting for rotation
    private Point2D.Double[] getCorners() {
        double half = CRATE_SIZE / 2.0;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        // square centered at the crate's local origin (0, 0), before being rotated and translated to world space
        double[][] local = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
        Point2D.Double[] corners = new Point2D.Double[4];

        for (int i = 0; i < 4; i++) {
            double localX = local[i][0];
            double localY = local[i][1];
            double worldX = localX * cos - localY * sin + x;
            double worldY = localX * sin + localY * cos + y;
            corners[i] = new Point2D.Double(worldX, worldY);
        }

        return corners;
    }

    // Returns the 4 corners of an axis-aligned rectangle
    private Point2D.Double[] getRectCorners(Rectangle r) {
       return new Point2D.Double[] {
           new Point2D.Double(r.x, r.y),
           new Point2D.Double(r.x + r.width, r.y),
           new Point2D.Double(r.x + r.width, r.y + r.height),
           new Point2D.Double(r.x, r.y + r.height)
       };
    }

    // Projects all corners onto an axis, returns [min, max]
    private double[] projectOntoAxis(Point2D.Double[] corners, double axis_coord_x, double axis_coord_y) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;

        for (Point2D.Double corner : corners) {
            double proj = corner.x * axis_coord_x + corner.y * axis_coord_y;
            min = Math.min(min, proj);
            max = Math.max(max, proj);
        }

        return new double[]{min, max};
    }

    // SAT test between the crate and an axis-aligned obstacle rectangle
    // Returns the minimum translation vector (MTV) to push the crate out, or null if no collision
    private Point2D.Double satResolve(Rectangle obstacleRect) {
        Point2D.Double[] crateCorners = getCorners();
        Point2D.Double[] obsCorners = getRectCorners(obstacleRect);

        double[][] axes = new double[4][2];

        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        axes[0] = new double[]{cos, sin};
        axes[1] = new double[]{-sin, cos};
        axes[2] = new double[]{1, 0};
        axes[3] = new double[]{0, 1};

        double minOverlap = Double.MAX_VALUE;
        double mtvX = 0, mtvY = 0;

        for (double[] axis : axes) {
            double axis_coord_X = axis[0];
            double axis_coord_Y = axis[1];

            double[] rangeA = projectOntoAxis(crateCorners, axis_coord_X, axis_coord_Y);
            double[] rangeB = projectOntoAxis(obsCorners, axis_coord_X, axis_coord_Y);

            if (rangeA[1] < rangeB[0] || rangeB[1] < rangeA[0]) {
                return null; // separating axis found means no collision
            }

            double overlap = Math.min(rangeA[1], rangeB[1]) - Math.max(rangeA[0], rangeB[0]);

            if (overlap < minOverlap) {
                minOverlap = overlap;

                double crateCenterProj = x * axis_coord_X + y * axis_coord_Y;
                double obsCenterProj = (rangeB[0] + rangeB[1]) / 2.0;

                double dir = (crateCenterProj < obsCenterProj) ? -1 : 1;
                mtvX =  axis_coord_X * overlap * dir;
                mtvY =  axis_coord_Y * overlap * dir;
            }
        }

        return new Point2D.Double(mtvX, mtvY);
    }

    /**
     * Keeps the crate legal against everything solid (walls, obstacles, and avatars) so a push/pull
     * should be consistent. excludeAvatar is the avatar currently applying the force (if any).
     */
    public void resolveObstacleCollisions(List<Obstacle> obstacles, List<Avatar> avatars, Avatar excludeAvatar,
                                          int panelW, int panelH) {
        double half = CRATE_SIZE / 2.0;
        double diag = half * Math.sqrt(2);

        x = Math.max(diag, Math.min(x, panelW - diag));
        y = Math.max(diag, Math.min(y, panelH - diag));

        for (Obstacle o : obstacles) {
            if (o == this) continue;
            if (!o.blocksAvatarMovement()) continue;

            Rectangle r = o.getCollisionBounds();
            if (r.isEmpty()) continue;

            Point2D.Double mtv = satResolve(r);
            if (mtv != null) {
                x += mtv.x;
                y += mtv.y;
            }
        }

        if (avatars == null) return;

        for (Avatar a : avatars) {
            if (a == excludeAvatar) continue;

            int ax = a.getX() + a.getRadius();
            int ay = a.getY() + a.getRadius();

            CollisionInfo info = checkAvatarCollision(ax, ay, a.getRadius());
            if (info == null) continue;

            x -= info.normalX * info.penetration;
            y -= info.normalY * info.penetration;
        }
    }

    // <--------- Check if Crate is inside Home (rotation taken into account) ---------->
    private boolean isFullyInsideHome(Rectangle homeBounds) {
        Point2D.Double[] corners = getCorners();

        for (Point2D.Double corner : corners) {
            if (!homeBounds.contains((int) corner.x, (int) corner.y)) {
                return false;
            }
        }

        return true;
    }


    @Override
    public boolean isFullyCollected() { return delivered && pendingProgress == 0; }


    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (isFullyCollected()) return;

        // Keep the crate legal each tick: still inside the play area
        // and resolved against any wall/static obstacle it might now be resting against
        resolveObstacleCollisions(obstacles, avatars, null, panelWidth, panelHeight);

        // check if inside Home
        for (Obstacle o: obstacles) {
            if (o instanceof Home h) {
                if (isFullyInsideHome(h.getPlacementBounds())) {
                    isCollected = true;
                    markDelivered();
                }
                break;
            }
        }
    }

    @Override
    public boolean blocksAvatarMovement() {
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() {
        double r = (CRATE_SIZE * Math.sqrt(2)) / 2.0;

        return new Rectangle(
            (int)(x - r),
            (int)(y - r),
            (int)(2 * r),
            (int)(2 * r)
        );
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle((int) (x - CRATE_SIZE / 2.0), (int) (y - CRATE_SIZE / 2.0), CRATE_SIZE, CRATE_SIZE);
    }

    @Override
    public void draw(Graphics g) {
        if (isCollected) return;
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.rotate(angle, x, y);
        g2d.drawImage(sprite, (int) (x - CRATE_SIZE / 2.0), (int) (y - CRATE_SIZE / 2.0), CRATE_SIZE, CRATE_SIZE, null);
        g2d.dispose();
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect((int) (x - CRATE_SIZE / 2.0), (int) (y - CRATE_SIZE / 2.0), CRATE_SIZE, CRATE_SIZE);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect((int) (x - CRATE_SIZE / 2.0), (int) (y - CRATE_SIZE / 2.0), CRATE_SIZE, CRATE_SIZE);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x + CRATE_SIZE / 2.0;
        this.y = y + CRATE_SIZE / 2.0;
    }


    @Override
    public int getWidth() { return CRATE_SIZE; }

    @Override
    public int getHeight() { return CRATE_SIZE; }

    public double getMass() { return mass; }

    public double getAngle() { return angle; }

    // <-------------- Send progress points to Home -------------->
    public void markDelivered() {
        if (!delivered) {
            delivered = true;
            pendingProgress = 1;
        }
    }

    @Override
    public int consumeProgress() {
        int p = pendingProgress;
        pendingProgress = 0;
        return p;
    }


    // <-------------------- Sensor methods ----------------------->
    @Override
    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        // transform world into crate local coordinates
        double cos = Math.cos(-angle);
        double sin = Math.sin(-angle);

        // move crate center to origin (center becomes (0,0))
        double rel_x = origin_x - x;
        double rel_y = origin_y - y;

        // rotate origin into crate space
        double new_origin_x = rel_x * cos - rel_y * sin;
        double new_origin_y = rel_x * sin + rel_y  * cos;

        // rotate direction into crate space
        double new_direction_x = direction_x * cos - direction_y * sin;
        double new_direction_y = direction_x * sin + direction_y * cos;

        double half = CRATE_SIZE / 2.0;

        // slab method
        double tx1, tx2;
        if (Math.abs(new_direction_x) < 1e-9) {
            if (new_origin_x < -half || new_origin_x > half) return -1;
            tx1 = Double.NEGATIVE_INFINITY;
            tx2 = Double.POSITIVE_INFINITY;
        } else {
            tx1 = (-half - new_origin_x) / new_direction_x;
            tx2 = (half - new_origin_x) / new_direction_x;
        }

        double ty1, ty2;
        if (Math.abs(new_direction_y) < 1e-9) {
            if (new_origin_y < -half || new_origin_y > half) return -1;
            ty1 = Double.NEGATIVE_INFINITY;
            ty2 = Double.POSITIVE_INFINITY;
        } else {
            ty1 = (-half - new_origin_y) / new_direction_y;
            ty2 = (half - new_origin_y) / new_direction_y;
        }

        double t_enter_x = Math.min(tx1, tx2);
        double t_exit_x = Math.max(tx1, tx2);

        double t_enter_y = Math.min(ty1, ty2);
        double t_exit_y = Math.max(ty1, ty2);

        double t_enter = Math.max(t_enter_x, t_enter_y);
        double t_exit = Math.min(t_exit_x, t_exit_y);

        // no hit
        if (t_exit < 0 || t_enter > t_exit) {
            return -1;
        }

        // ray starts inside box, though this may never happen
        if (t_enter < 0) return (float) t_exit;

        return (float) t_enter;
    }
}

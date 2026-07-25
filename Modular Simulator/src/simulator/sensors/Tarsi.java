package simulator.sensors;

import simulator.avatars.Avatar;
import simulator.obstacles.Battery;
import simulator.obstacles.Crate;
import simulator.obstacles.Home;
import simulator.obstacles.Leaf;
import simulator.obstacles.Obstacle;

import java.awt.*;
import java.util.List;

/** True (1.0) only when the avatar's full bounding box is contained inside Home's bounds. */
public class Tarsi implements Sensor {
    private static final int QUERY_RANGE = 100;
    private static final double TOUCH_MARGIN = 2.0; // px beyond collision radius counts as "touching"

    @Override
    public String getName() { return "Touch"; }

    @Override
    public int getOutputSize() { return 1; }

    @Override
    public float[] sense(Avatar self, Environment env) {
        float[] touchData = new float[TouchChannel.values().length];

        int cx = self.getX() + self.getRadius();
        int cy = self.getY() + self.getRadius();
        double radius = self.getRadius();

        boolean inHome = false;
        boolean touchingObstacle = false;
        boolean touchingCrate = false;
        boolean touchingLeaf = false;
        boolean touchingBattery = false;

        List<Obstacle> nearby = env.getObstaclesNear(cx, cy, QUERY_RANGE);
        for (Obstacle o : nearby) {
            if (o instanceof Home && o.getPlacementBounds().contains(self.getBounds())) {
                inHome = true;
                continue;
            }

            if (o instanceof Battery) {
                if (circleTouchesRect(cx, cy, radius, o.getCollisionBounds())) {
                    touchingBattery = true;
                }
                continue;
            }

            if (o instanceof Leaf) {
                if (circleTouchesRect(cx, cy, radius, o.getCollisionBounds())) {
                    touchingLeaf = true;
                }
                continue;
            }

            if (o instanceof Crate crate) {
                if (crate.checkAvatarCollision(cx, cy, radius) != null) {
                    touchingCrate = true;
                }
                continue;
            }

            if (!o.blocksAvatarMovement()) continue; // remaining non-blocking obstacle types stay untouched

            if (circleTouchesRect(cx, cy, radius, o.getCollisionBounds())) {
                touchingObstacle = true;
            }
        }

        boolean touchingAvatar = false;
        for (Avatar other : env.getAvatarsNear(cx, cy, QUERY_RANGE)) {
            if (other == self) continue;

            int oRadius = other.getRadius();
            int ox = other.getX() + oRadius;
            int oy = other.getY() + oRadius;

            double dx = cx - ox;
            double dy = cy - oy;
            double reach = radius + oRadius + TOUCH_MARGIN;

            if (dx * dx + dy * dy < reach * reach) {
                touchingAvatar = true;
                break;
            }
        }

        touchData[TouchChannel.IN_HOME.getIndex()] = inHome ? 1.0f : 0.0f;
        touchData[TouchChannel.TOUCHING_OBSTACLE.getIndex()] = touchingObstacle ? 1.0f : 0.0f;
        touchData[TouchChannel.TOUCHING_AVATAR.getIndex()] = touchingAvatar ? 1.0f : 0.0f;
        touchData[TouchChannel.TOUCHING_BATTERY.getIndex()] = touchingBattery ? 1.0f : 0.0f;
        touchData[TouchChannel.TOUCHING_LEAF.getIndex()] = touchingLeaf ? 1.0f : 0.0f;
        touchData[TouchChannel.TOUCHING_CRATE.getIndex()] = touchingCrate ? 1.0f : 0.0f;

        return touchData;
    }

    private boolean circleTouchesRect(double cx, double cy, double radius, Rectangle r) {
        if (r.isEmpty()) return false;
        double closestX = Math.max(r.x, Math.min(cx, r.x + r.width));
        double closestY = Math.max(r.y, Math.min(cy, r.y + r.height));

        double dx = cx - closestX;
        double dy = cy - closestY;

        double reach = radius + TOUCH_MARGIN;
        return dx * dx + dy * dy <= reach * reach;
    }
}
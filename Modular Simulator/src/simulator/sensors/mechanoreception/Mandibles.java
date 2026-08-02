package simulator.sensors.mechanoreception;

import simulator.avatars.Avatar;
import simulator.obstacles.Crate;
import simulator.obstacles.Obstacle;
import simulator.sensors.CategoryReading;
import simulator.sensors.Environment;
import simulator.sensors.Sensor;
import simulator.sensors.SensorCategory;

import java.awt.Rectangle;
import java.util.List;

/**
 * Mechanoreception for crate cooperation: reports the nearest crate's pose
 * (once in range) and which of its 8 grip slots are currently occupied by
 * another avatar — the geometry Tarsi's plain touch boolean can't give.
 */
public class Mandibles implements Sensor {
    private static final double SENSE_RANGE = 120.0;
    private static final double GRIP_MARGIN = 10.0;       // mirrors AntAgent.GRIP_MARGIN
    private static final double SLOT_CLAIM_RADIUS = 20.0;
    private static final int SLOT_QUERY_RADIUS = 100;

    @Override
    public SensorCategory getCategory() {
        return SensorCategory.MECHANO;
    }

    @Override
    public CategoryReading sense(Avatar self, Environment env) {
        int avatarCx = self.getX() + self.getRadius();
        int avatarCy = self.getY() + self.getRadius();
        double radius = self.getRadius();

        Crate nearest = null;
        double nearestDistSquared = Double.MAX_VALUE;

        for (Obstacle o : env.getObstaclesNear(avatarCx, avatarCy, (int) SENSE_RANGE)) {
            if (!(o instanceof Crate crate)) continue;

            Rectangle b = crate.getPlacementBounds();
            double crateCx = b.x + b.width / 2.0;
            double crateCy = b.y + b.height / 2.0;

            double distanceSquared = (crateCx - avatarCx) * (crateCx - avatarCx) + (crateCy - avatarCy) * (crateCy - avatarCy);

            if (distanceSquared < nearestDistSquared) {
                nearestDistSquared = distanceSquared;
                nearest = crate;
            }
        }

        if (nearest == null) return MechanoReading.EMPTY;

        Rectangle b = nearest.getPlacementBounds();
        double crateCx = b.x + b.width / 2.0;
        double crateCy = b.y + b.height / 2.0;
        double crateAngle = nearest.getAngle();

        boolean gripped = nearest.checkAvatarCollision(avatarCx, avatarCy, radius + GRIP_MARGIN) != null;

        boolean[] occupied = new boolean[CrateSlots.SLOT_COUNT];
        List<Avatar> nearbyAvatars = env.getAvatarsNear((int) crateCx, (int) crateCy, SLOT_QUERY_RADIUS);

        for (int slot = 0; slot < CrateSlots.SLOT_COUNT; slot++) {
            CrateSlots.SlotPose pose = CrateSlots.worldPose(crateCx, crateCy, crateAngle, slot);
            double standX = pose.standX(radius);
            double standY = pose.standY(radius);

            for (Avatar other : nearbyAvatars) {
                if (other == self) continue;
                double ox = other.getX() + other.getRadius();
                double oy = other.getY() + other.getRadius();
                double dx = ox - standX;
                double dy = oy - standY;
                if (dx * dx + dy * dy <= SLOT_CLAIM_RADIUS * SLOT_CLAIM_RADIUS) {
                    occupied[slot] = true;
                    break;
                }
            }
        }

        return new MechanoReading(true, gripped, crateCx, crateCy, crateAngle, occupied);
    }
}
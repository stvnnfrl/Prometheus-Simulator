package simulator.sensors.mechanoreception;

import simulator.obstacles.Crate;
import simulator.ui.GameModel;

/**
 * Pure geometry for the 8 crate grip slots (2 per side — crate is 80x80,
 * avatars are 40x40, so exactly two fit per face with no overlap). Shared by
 * Mandibles (occupancy sensing) and CrateHelpStrategy (navigation) so both
 * agree on the exact same slot definitions.
 */
public class CrateSlots {
    public static final int SLOT_COUNT = 8;
    public static final double HALF = Crate.CRATE_SIZE / 2.0;
    private static final double TANGENT_OFFSENT = GameModel.AVATAR_SIZE / 2.0;

    private CrateSlots() {}

    public record SlotPose(double contactX, double contactY, double normalX, double normalY) {
        /** Where an avatar's center should stand to sit flush against this slot. */
        public double standX(double avatarRadius) { return contactX + normalX * avatarRadius; }
        public double standY(double avatarRadius) { return contactY + normalY * avatarRadius; }
    }

    private record LocalFrame(double lx, double ly, double normalizedLx, double normalizedLy) {}


    // slot 0..7 = TOP-A/B, BOTTOM-A/B, LEFT-A/B, RIGHT-A/B
    public static SlotPose worldPose(double crateCenterX, double crateCenterY, double crateAngle, int slot) {
        LocalFrame f = getLocalFrame(slot);

        double cos = Math.cos(crateAngle);
        double sin = Math.sin(crateAngle);

        double worldX = f.lx() * cos - f.ly() * sin + crateCenterX;
        double worldY = f.lx() * sin + f.ly() * cos + crateCenterY;
        double worldNX = f.normalizedLx() * cos - f.normalizedLy() * sin;
        double worldNY = f.normalizedLx() * sin + f.normalizedLy() * cos;

        return new SlotPose(worldX, worldY, worldNX, worldNY);
    }


    private static LocalFrame getLocalFrame(int slot) {
        double tangentOffset = ((slot % 2 == 1) ? TANGENT_OFFSENT : -TANGENT_OFFSENT);
        int side = slot / 2; // 0=TOP, 1=BOTTOM, 2=LEFT, 3=RIGHT

        return switch (side) {
            case 0 -> new LocalFrame(tangentOffset, -HALF, 0, -1);
            case 1 -> new LocalFrame(tangentOffset, HALF, 0, 1);
            case 2 -> new LocalFrame(-HALF, tangentOffset, -1, 0);
            case 3 -> new LocalFrame(HALF, tangentOffset, 1, 0);
            default -> throw new IllegalArgumentException("slot must be 0..7, got " + slot);
        };
    }

}

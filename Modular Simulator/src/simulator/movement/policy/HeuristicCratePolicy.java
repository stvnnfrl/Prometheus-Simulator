package simulator.movement.policy;

import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.memory.CrateResistanceMemory;
import simulator.memory.PathIntegrationMemory;
import simulator.sensors.mechanoreception.CrateSlots;
import simulator.sensors.mechanoreception.MechanoReading;

public class HeuristicCratePolicy implements CrateDecisionPolicy {
    private static final double WORK_DOT_EPSILON = 0.15; // treat |dot| < ε as approximately perpendicular
    private static final int STUCK_TICKS_LIMIT = 120; // ~2s at 60tps stuck unable to push/pull before giving up this slot

    private int stuckTicks = 0;

    @Override
    public int chooseSlot(MechanoReading grip, Avatar self) {
        double crateCenterX = grip.crateCenterX();
        double crateCenterY = grip.crateCenterY();
        double crateAngle = grip.crateAngle();

        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();

        int best = -1;
        double bestDistSquared = Double.MAX_VALUE;

        for (int s = 0; s < CrateSlots.SLOT_COUNT; s++) {
            if (grip.isSlotOccupied(s)) continue;

            CrateSlots.SlotPose pose = CrateSlots.worldPose(crateCenterX, crateCenterY, crateAngle, s);
            double dx = pose.standX(self.getRadius()) - selfCx;
            double dy = pose.standY(self.getRadius()) - selfCy;
            double distSquared = dx * dx + dy * dy;

            if (distSquared < bestDistSquared) {
                bestDistSquared = distSquared;
                best = s;
            }
        }

        return best;
    }

    @Override
    public CrateAction chooseAction(MechanoReading grip, PathIntegrationMemory path, Avatar self, CrateSlots.SlotPose pose) {
        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();

        double crateToHomeX = path.getVectorHomeX() + (selfCx - grip.crateCenterX());
        double crateToHomeY = path.getVectorHomeY() + (selfCy - grip.crateCenterY());
        double crateHomeLen = Math.hypot(crateToHomeX, crateToHomeY);

        double dot = (crateHomeLen > 1e-6)
            ? (pose.normalX() * crateToHomeX + pose.normalY() * crateToHomeY) / crateHomeLen
            : 0.0;

        if (Math.abs(dot) < WORK_DOT_EPSILON) {
            stuckTicks++;
            return CrateAction.MOVE;
        }

        stuckTicks = 0;
        return (dot > 0) ? CrateAction.PULL : CrateAction.PUSH;
    }

    @Override
    public boolean shouldRelease(MechanoReading grip, PathIntegrationMemory path, CrateResistanceMemory resistance, Avatar self, int currentSlot) {
        return stuckTicks > STUCK_TICKS_LIMIT;
    }
}

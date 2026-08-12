package simulator.movement.policy;

import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.memory.CrateResistanceMemory;
import simulator.memory.PathIntegrationMemory;
import simulator.sensors.mechanoreception.CrateSlots;
import simulator.sensors.mechanoreception.MechanoReading;

/**
 * The swappable part of crate-help behavior: which grip slot to target, and
 * once there, whether to push, pull, or hold. Everything else (the
 * SEARCHING phase) stays in CrateHelpStrategy no matter which policy is
 * plugged in.
 */
public interface CrateDecisionPolicy {
    /** Which slot to target next, or -1 if none looks viable right now. */
    int chooseSlot(MechanoReading grip, Avatar self);

    /** Push, pull, or hold (CrateAction.MOVE) for the slot currently being worked. */
    CrateAction chooseAction(MechanoReading grip, PathIntegrationMemory path, Avatar self, CrateSlots.SlotPose pose);

    /** True if the ant should give up on this crate entirely right now, regardless of current slot and phase. */
    boolean shouldRelease(MechanoReading grip, PathIntegrationMemory path, CrateResistanceMemory resistance,
                          Avatar self, int currentSlot);
}

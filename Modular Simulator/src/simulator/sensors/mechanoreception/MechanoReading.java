package simulator.sensors.mechanoreception;

import simulator.sensors.CategoryReading;

public record MechanoReading(
    boolean cratePresent,
    boolean crateGripped,
    double crateCenterX,
    double crateCenterY,
    double crateAngle,
    boolean[] slotOccupied
) implements CategoryReading {

    public static final MechanoReading EMPTY = new MechanoReading(false, false, 0, 0, 0, new boolean[CrateSlots.SLOT_COUNT]);

    public boolean isSlotOccupied(int slot) {
        return slotOccupied != null && slot >= 0 && slot < slotOccupied.length && slotOccupied[slot];
    }

    @Override
    public float[] toVector() {
        float[] result = new float[5 + slotOccupied.length];
        result[0] = cratePresent ? 1f : 0f;
        result[1] = crateGripped ? 1f : 0f;
        result[2] = (float) crateCenterX;
        result[3] = (float) crateCenterY;
        result[4] = (float) crateAngle;
        for (int i = 0; i < slotOccupied.length; i++) {
            result[5 + i] = slotOccupied[i] ? 1f : 0f;
        }
        return result;
    }
}

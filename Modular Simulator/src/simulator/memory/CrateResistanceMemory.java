package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;
import simulator.sensors.mechanoreception.MechanoReading;


/**
 * This memory tracks how much the crate has actually been moving while this ant works it, smoothed over recent ticks.
 */
public class CrateResistanceMemory implements Memory {
    private static final double EMA_ALPHA = 0.07;

    private Double lastCrateX = null;
    private Double lastCrateY = null;
    private double displacementEma = 0.0;

    @Override
    public String getName() { return "CrateResistance"; }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        MechanoReading grip = reading.mechano();

        if (!grip.cratePresent()) {
            lastCrateX = null;
            lastCrateY = null;
            displacementEma = 0.0;
            return;
        }

        if (lastCrateX != null) {
            double dx = grip.crateCenterX() - lastCrateX;
            double dy = grip.crateCenterY() - lastCrateY;
            double thisTick = Math.hypot(dx, dy);
            displacementEma = EMA_ALPHA * thisTick + (1 - EMA_ALPHA) * displacementEma;
        }

        lastCrateX = grip.crateCenterX();
        lastCrateY = grip.crateCenterY();
    }

    public double getDisplacementEma() { return displacementEma; }
}

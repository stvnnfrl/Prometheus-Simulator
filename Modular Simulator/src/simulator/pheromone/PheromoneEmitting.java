package simulator.pheromone;

/**
 * Optional interface for objects that emit pheromones.
 * The caller deposits the pheromone at the emitter's current position.
 * This interface only specifies the pheromone type and amount.
 */
public interface PheromoneEmitting {
    /** Null when nothing should be deposited this tick. */
    PheromoneDeposit pendingDeposit();

    record PheromoneDeposit(PheromoneType type, double amount) {}
}
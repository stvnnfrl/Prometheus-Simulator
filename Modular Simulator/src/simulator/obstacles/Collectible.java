package simulator.obstacles;

public interface Collectible extends Obstacle {

    void markDelivered();

    /**
     * Pull-based polling pattern
     * Returns how many delivery "points" this collectible has earned since the last call, then resets that count to 0.
     * Home calls this in update() (per-tick) on every collectible and sums the result into its own counter.
     * This lets each collectible decide its own delivery condition (deposited by avatar, fully pushed into Home, etc.)
     * while Home stays completely generic.
     */
    int consumeProgress();



    boolean isFullyCollected();
    int getWidth();
    int getHeight();
}

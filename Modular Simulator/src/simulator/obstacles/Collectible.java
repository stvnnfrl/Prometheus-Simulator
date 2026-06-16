package simulator.obstacles;

public interface Collectible extends Obstacle {
    boolean isFullyCollected();
    int getWidth();
    int getHeight();
}

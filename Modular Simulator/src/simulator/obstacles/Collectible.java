package simulator.obstacles;

public interface Collectible extends Obstacle {
    boolean isCollected();

    int getWidth();
    int getHeight();
}

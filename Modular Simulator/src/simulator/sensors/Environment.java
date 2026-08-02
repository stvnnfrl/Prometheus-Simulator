package simulator.sensors;

import simulator.avatars.Avatar;
import simulator.obstacles.Obstacle;
import simulator.pheromone.PheromoneType;

import java.util.List;

/**
 * The only thing sensors are allowed to query about the world.
 * GameModel implements this interface.
 */
public interface Environment {
    int getCanvasWidth();
    int getCanvasHeight();
    List<Obstacle> getObstaclesNear(int cx, int cy, int range);
    List<Avatar> getAvatarsNear(int cx, int cy, int range);

    double samplePheromone(PheromoneType type, double worldX, double worldY);
    void depositPheromone(PheromoneType type, double worldX, double worldY, double amount);
}

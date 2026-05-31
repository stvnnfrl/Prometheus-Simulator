package simulator.ui;

import simulator.avatars.*;
import simulator.movement.*;
import simulator.obstacles.*;


import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameModel {
    private static final int NUM_AVATARS = 12;
    private static final int AVATAR_SIZE = 50;

    private final SpatialGrid spatialGrid;

    private final List<Obstacle> obstacles;
    private final Avatar[] avatars;
    private MovementStrategy movementStrategy = new RandomWalkStrategy();

    private final Random rng;

    public GameModel() {
        this.spatialGrid = new SpatialGrid(80);

        this.obstacles = new ArrayList<>();
        this.avatars = new Avatar[NUM_AVATARS];

        this.rng = new Random();
    }

    public void initiate(int canvas_width, int canvas_height) {
        // Place avatars randomly
        for (int i = 0; i < NUM_AVATARS; i++) {
            int x = rng.nextInt(Math.max(1,  canvas_width - AVATAR_SIZE));
            int y = rng.nextInt(Math.max(1, canvas_height - AVATAR_SIZE));
            avatars[i] = new RobotAgent(x, y, AVATAR_SIZE,"/RobotAgent.png");
        }

        // Default obstacles
        obstacles.add(new StaticRectObstacle(200, 150, 100, 200, new Color(180, 180, 180)));
        obstacles.add(new StaticRectObstacle(550, 300, 160, 100, new Color(150, 150, 150)));
        obstacles.add(new MovingRectObstacle(350, 60, 90, 80, 3, 2, new Color(200, 160, 160)));

        scatterAvatarsToNonOverlapping(canvas_width, canvas_height);
    }


    public Avatar[]getAvatars() {
        return avatars;
    }

    public List<Obstacle> getObstacles() {
        return obstacles;
    }

    // <-------------------- Methods for movement --------------------------->
    public MovementStrategy getMovementStrategy() {
        return movementStrategy;
    }

    public void setMovementStrategy(MovementStrategy strategy) {
        movementStrategy = strategy;
    }


    // <-------------------- Methods for obstacles -------------------------->
    public void addStaticObstacle(int x, int y, int w, int h) {
        Color c = new Color(160 + rng.nextInt(90), 160 + rng.nextInt(90), 160 + rng.nextInt(90));
        obstacles.add(new StaticRectObstacle(x, y, w, h, c));
    }

    public void addRandomMovingObstacle(int canvas_width, int canvas_height) {
        int w = 60 + rng.nextInt(80);
        int h = 40 + rng.nextInt(70);
        int x = rng.nextInt(Math.max(1, canvas_width  - w));
        int y = rng.nextInt(Math.max(1, canvas_height - h));
        int vx = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));
        int vy = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));
        Color c = new Color(200, 170 + rng.nextInt(70), 170 + rng.nextInt(70));
        obstacles.add(new MovingRectObstacle(x, y, w, h, vx, vy, c));
    }

    public void clearObstacles() {
        obstacles.clear();
    }


    // <-------------------- Canvas update ------------------------->
    public void update(int canvas_width, int canvas_height) {
        // Update dynamic obstacles first (avatar-safe)
        for (Obstacle obs : obstacles) {
            obs.update(canvas_width, canvas_height, java.util.Arrays.asList(avatars));
        }

        // Move avatars with per-pixel collision safety
        for (int i = 0; i < avatars.length; i++) {
            avatars[i].step(movementStrategy, canvas_width, canvas_height, obstacles, avatars, i, new Random(rng.nextLong()));
        }
    }


    // <-------------------- Helper methods ------------------------>
    private void scatterAvatarsToNonOverlapping(int canvas_width, int canvas_height) {
        for (int i = 0; i < avatars.length; i++) {
            Avatar a = avatars[i];
            int attempts = 0;
            while (overlapsSomething(a.getBounds(), i)) {
                int x = rng.nextInt(Math.max(1,  canvas_width - AVATAR_SIZE));
                int y = rng.nextInt(Math.max(1, canvas_height - AVATAR_SIZE));
                a.setPosition(x, y);
                attempts++;
                if (attempts > 2000) break;
            }
        }
    }

    private boolean overlapsSomething(Rectangle r, int upToAvatarIndex) {
        for (Obstacle o : obstacles) {
            if (o.getBounds().intersects(r)) return true;
        }
        for (int j = 0; j < upToAvatarIndex; j++) {
            if (avatars[j].getBounds().intersects(r)) return true;
        }
        return false;
    }
}

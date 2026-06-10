package simulator.ui;

import simulator.avatars.*;
import simulator.movement.*;
import simulator.obstacles.*;
import simulator.obstacles.FloorButton;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameModel {
    private int canvasWidth, canvasHeight;
    private static final int NUM_AVATARS = 12;
    private static final int AVATAR_SIZE = 35;

    private final SpatialGrid spatialGrid;

    private final List<Obstacle> obstacles;
    private final List<Avatar> avatars;
    private MovementStrategy movementStrategy = new RandomWalkStrategy();

    private final Random rng;

    private int doorCount = 0;
    private int buttonCount = 0;

    private static final int NUM_BATTERIES = 6;
    private static final int NUM_LEAVES = 6;

    public GameModel() {
        this.spatialGrid = new SpatialGrid(80);

        this.obstacles = new ArrayList<>();
        this.avatars = new ArrayList<>();

        this.rng = new Random(42L);
    }

    public void initiate(int canvas_width, int canvas_height) {
        this.canvasWidth = canvas_width;
        this.canvasHeight = canvas_height;

        // Default obstacles
        Home h = new Home(700, 450);
        Obstacle ob1 = new StaticRectObstacle(200, 150, 100, 200, new Color(180, 180, 180));
        Obstacle ob2 = new StaticRectObstacle(550, 300, 160, 100, new Color(150, 150, 150));

        obstacles.add(ob1);
        obstacles.add(ob2);
        obstacles.add(h);

        spatialGrid.insertObstacle(ob1);
        spatialGrid.insertObstacle(ob2);
        spatialGrid.insertObstacle(h);

        // <-- initiate collectibles here, change values here by adding JTextFields??
        List<Collectible> collectibles = new ArrayList<>();

        for (int i = 0; i < 4; i++) collectibles.add(new Battery(0, 0));
        for (int i = 0; i < 4; i++) collectibles.add(new Leaf(0, 0));

        spawnCollectibles(this.canvasWidth, this.canvasHeight, collectibles);

        long totalCount = obstacles.stream()
            .filter(o -> o instanceof Collectible)
            .count();

        h.setTotalCollectible((int) totalCount);

        scatterAvatarsToNonOverlapping(canvas_width, canvas_height);
    }


    public  List<Avatar> getAvatars() { return avatars; }

    public List<Obstacle> getObstacles() { return obstacles; }

    // <-------------------- Methods for movement --------------------------->
    public MovementStrategy getMovementStrategy() {
        return movementStrategy;
    }

    public void setMovementStrategy(MovementStrategy strategy) {
        movementStrategy = strategy;
    }


    // <-------------------- Methods for obstacles -------------------------->
    public void addRandomMovingObstacle(int canvas_width, int canvas_height) {
        int w = 60 + rng.nextInt(80);
        int h = 40 + rng.nextInt(70);
        int x = rng.nextInt(Math.max(1, canvas_width  - w));
        int y = rng.nextInt(Math.max(1, canvas_height - h));
        int vx = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));
        int vy = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));

        Color c = new Color(200, 170 + rng.nextInt(70), 170 + rng.nextInt(70));
        Obstacle obs = new MovingRectObstacle(x, y, w, h, vx, vy, c);
        obstacles.add(obs);
        spatialGrid.insertObstacle(obs);
    }

    public void addObstacle(Obstacle obs) {
        obstacles.add(obs);
        spatialGrid.insertObstacle(obs);
    }

    public Obstacle createStaticObstacle(int x, int y, int w, int h) {
        Color c = new Color(160 + rng.nextInt(90), 160 + rng.nextInt(90), 160 + rng.nextInt(90));
        return new StaticRectObstacle(x, y, w, h, c);
    }

    // <---------------------------- Door methods ------------------------>
    public Obstacle createDoor(int x, int y) {
        if (doorCount >= 3) return null;
        return switch (doorCount) {
            case 0 -> new Door(x, y, new Color(0x1eff00));
            case 1 -> new Door(x, y, new Color(0xeb1300));
            case 2 -> new Door(x, y, new Color(0x005bff));
            default -> null;
        };
    }

    public int getDoorCount() { return doorCount; }

    public void incrementDoorCount() { doorCount++; }

    // <------------------------ Button methods ---------------------------->
    public Obstacle createButton(int x, int y) {
        if (buttonCount >= doorCount) return null;

        Door linked = getDoorByIndex(buttonCount);

        return switch (buttonCount) {
            case 0 -> new FloorButton("/Button1.png", x, y, linked);
            case 1 -> new FloorButton("/Button2.png", x, y, linked);
            case 2 -> new FloorButton("/Button3.png", x, y, linked);
            default -> null;
        };
    }

    private Door getDoorByIndex(int index) {
        Color target = switch (index) {
            case 0 -> new Color(0x1eff00);
            case 1 -> new Color(0xeb1300);
            case 2 -> new Color(0x005bff);
            default -> null;
        };

        for (Obstacle o : obstacles) {
            if (o instanceof Door door && door.getColor().equals(target)) return door;
        }

        return null;
    }


    public int getButtonCount() { return buttonCount; }

    public void incrementButtonCount() { buttonCount++; }

    // <------------------------ Clear method ---------------------------->
    public void clearObstacles() {
        obstacles.removeIf(o -> !(o instanceof Home));
        spatialGrid.clearObstacles();

        obstacles.forEach(spatialGrid::insertObstacle);

        doorCount = 0;
        buttonCount = 0;

        // Reset the counter of Home
        Home home = ((Home) obstacles.getFirst());
        home.resetCollected();

        // Reset the collectibles
        List<Collectible> collectibles = new ArrayList<>();
        for (int i = 0; i < NUM_BATTERIES; i++) collectibles.add(new Battery(0, 0));
        for (int i = 0; i < NUM_LEAVES; i++) collectibles.add(new Leaf(0, 0));

        spawnCollectibles(canvasWidth, canvasHeight, collectibles);

        long totalCount = obstacles.stream()
            .filter(o -> o instanceof Collectible)
            .count();

        home.setTotalCollectible((int) totalCount);
    }


    // <-------------------- Canvas update ------------------------->
    public void update(int canvas_width, int canvas_height) {
        // Update dynamic obstacles first (avatar-safe)
        for (Obstacle obs : obstacles) {
            obs.update(canvas_width, canvas_height, avatars);
            spatialGrid.updateObstacle(obs);
        }

        // Move avatars with per-pixel collision safety
        for (Avatar a : avatars) {
            Rectangle bounds = a.getBounds();

            int r = a.getRadius();
            Rectangle expandedBounds = new Rectangle(
                bounds.x - r,
                bounds.y - r,
                bounds.width + 2 * r,
                bounds.height + 2 * r
            );

            List<Obstacle> nearbyObs = spatialGrid.getNearbyObstacles(expandedBounds);
            List<Avatar> nearbyAvatars = spatialGrid.getNearbyAvatars(expandedBounds);

            a.step(movementStrategy, canvas_width, canvas_height, nearbyObs, nearbyAvatars, new Random(rng.nextLong()));
            spatialGrid.updateAvatar(a);
        }
    }


    // <----------------------- Helpers ---------------------------->
    private void scatterAvatarsToNonOverlapping(int canvas_width, int canvas_height) {
        for (int i = 0; i < NUM_AVATARS; i++) {
            Avatar a = new RobotAgent(0, 0, AVATAR_SIZE);
            int attempts = 0;
            boolean placed = false;

            while (attempts < 2000) {
                int x = rng.nextInt(Math.max(1, canvas_width - AVATAR_SIZE));
                int y = rng.nextInt(Math.max(1, canvas_height - AVATAR_SIZE));

                a.setPosition(x, y);
                Rectangle r = a.getBounds();

                if (!overlapsSomething(r)) {
                    placed = true;
                    break;
                }
                attempts++;
            }

            if (placed) {
                spatialGrid.insertAvatar(a);
                avatars.add(a);
            }
        }
    }

    private boolean overlapsSomething(Rectangle candidate_pos) {
        for (Obstacle o : spatialGrid.getNearbyObstacles(candidate_pos)) {
            if (o.getPlacementBounds().intersects(candidate_pos)) return true;
        }
        for (Avatar a : spatialGrid.getNearbyAvatars(candidate_pos)) {
            if (a.getBounds().intersects(candidate_pos)) return true;
        }
        return false;
    }


    // <------------------- Using the spacial grid ------------------->
    public List<Obstacle> getNearbyObstacles(Rectangle r) {
        return spatialGrid.getNearbyObstacles(r);
    }

    public List<Avatar> getNearbyAvatars(Rectangle r) {
        return spatialGrid.getNearbyAvatars(r);
    }

    // <---------------- Adding collectibles on the map ----------------->
    private void spawnCollectibles(int canvasWidth, int canvasHeight, List<Collectible> toSpawn) {
        int attempts = 0;

        for (Collectible item : toSpawn) {
            attempts = 0;
            while (attempts < 1000) {
                int w = item.getWidth();
                int h = item.getHeight();
                int x = rng.nextInt(canvasWidth - w);
                int y = rng.nextInt(canvasHeight - h);
                item.setPosition(x, y);
                Rectangle candidate = new Rectangle(x, y, w, h);

                boolean blocked = obstacles.stream()
                    .filter(o -> o instanceof StaticRectObstacle || o instanceof Door || o instanceof Home)
                    .anyMatch(o -> o.getPlacementBounds().intersects(candidate));

                if (!blocked) {
                    obstacles.add(item);
                    spatialGrid.insertObstacle(item);
                    break;
                }

                attempts++;
            }
        }
    }
}

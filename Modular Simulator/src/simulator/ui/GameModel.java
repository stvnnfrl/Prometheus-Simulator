package simulator.ui;

import simulator.avatars.*;
import simulator.movement.*;
import simulator.obstacles.*;
import simulator.sensors.Environment;
import simulator.pheromone.*;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public class GameModel implements Environment {
    private int canvasWidth, canvasHeight;
    private static final int NUM_AVATARS = 4; // 12 originally
    public static final int AVATAR_SIZE = 40;

    private Supplier<MovementStrategy> currentStrategyFactory = RandomWalkStrategy::new;

    private final SpatialGrid spatialGrid;
    private final PheromoneGrid pheromoneGrid;

    private final List<Obstacle> obstacles;
    private final List<Avatar> avatars;

    private final Random rng;

    private int doorCount = 0;
    private int buttonCount = 0;

    public GameModel() {
        this.spatialGrid = new SpatialGrid(80);
        this.pheromoneGrid = new PheromoneGrid(10);

        this.obstacles = new ArrayList<>();
        this.avatars = new ArrayList<>();

        this.rng = new Random(42L);
    }

    public void initiate(int canvas_width, int canvas_height) {
        this.canvasWidth = canvas_width;
        this.canvasHeight = canvas_height;

        // Default obstacles
        Home h = new Home(400, 300); // (30, 450) originally
        Obstacle ob1 = new StaticRectObstacle(200, 150, 100, 200, new Color(180, 180, 180));
        Obstacle ob2 = new StaticRectObstacle(550, 300, 160, 100, new Color(150, 150, 150));

        obstacles.add(ob1);
        obstacles.add(ob2);
        obstacles.add(h);

        spatialGrid.insertObstacle(ob1);
        spatialGrid.insertObstacle(ob2);
        spatialGrid.insertObstacle(h);

        scatterAvatarsToNonOverlapping(canvas_width, canvas_height);
    }

    public void spawnCollectibles() {
        List<Collectible> collectibles = new ArrayList<>();

        int numberOfBatteries = 4;
        int numberOfLeaves = 1;
        int numberOfCrates = 1;

        for (int i = 0; i < numberOfBatteries; i++) collectibles.add(new Battery(0, 0));
        for (int i = 0; i < numberOfLeaves; i++) collectibles.add(new Leaf(0, 0));
        for (int i = 0; i < numberOfCrates; i++) collectibles.add(new Crate(0, 0));

        scatterCollectibles(this.canvasWidth, this.canvasHeight, collectibles);

        Home h = (Home) obstacles.stream()
            .filter(o -> o instanceof Home)
            .findFirst()
            .orElse(null);

        if (h != null) h.setTotalCollectible(numberOfBatteries + numberOfLeaves * Leaf.MAX_HP + numberOfCrates);
    }

    public  List<Avatar> getAvatars() { return avatars; }

    public List<Obstacle> getObstacles() { return obstacles; }

    public PheromoneGrid getPheromoneGrid() { return pheromoneGrid; }

    // <-------------------- Methods for movement --------------------------->
    public void setMovementStrategy(Supplier<MovementStrategy> factory) {
        this.currentStrategyFactory = factory;
        for (Avatar a : avatars) {
            a.setStrategy(factory.get());
        }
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


    // <-------------------- Door methods ------------------------>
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
        obstacles.removeIf(o -> !(o instanceof Home || o instanceof Collectible));
        spatialGrid.clearObstacles();

        obstacles.forEach(spatialGrid::insertObstacle);

        doorCount = 0;
        buttonCount = 0;
    }


    // <-------------------- Canvas update ------------------------->
    public void update(int canvas_width, int canvas_height) {
        // Decay the grid first
        pheromoneGrid.diffuseAndDecayAll();

        // Update obstacles first (avatar-safe)
        for (Obstacle obs : obstacles) {
            obs.update(canvas_width, canvas_height, avatars, obstacles);
            spatialGrid.updateObstacle(obs);

            if (obs instanceof PheromoneEmitting emitting) {
                PheromoneEmitting.PheromoneDeposit deposit = emitting.pendingDeposit();
                if (deposit != null) {
                    Rectangle b = obs.getPlacementBounds();
                    pheromoneGrid.deposit(deposit.type(), b.getCenterX(), b.getCenterY(), deposit.amount());
                }
            }
        }

        // Remove fully collected collectibles from grid and list
        obstacles.removeIf(o -> {
            if (o instanceof Collectible c && c.isFullyCollected()) {
                spatialGrid.removeObstacle(o);
                return true;
            }
            return false;
        });

        // Move avatars with per-pixel collision safety
        for (Avatar a : avatars) {
            a.step( this, new Random(rng.nextLong()));
            spatialGrid.updateAvatar(a);
        }
    }


    // <----------------------- Avatar methods ---------------------------->
    private void scatterAvatarsToNonOverlapping(int canvas_width, int canvas_height) {
        for (int i = 0; i < NUM_AVATARS; i++) {
            int attempts = 0;
            boolean placed = false;

            int chosenX = 0; int chosenY =0;

            while (attempts < 2000) {
                int x = rng.nextInt(Math.max(1, canvas_width - AVATAR_SIZE));
                int y = rng.nextInt(Math.max(1, canvas_height - AVATAR_SIZE));

                Rectangle r = new Rectangle(x, y, AVATAR_SIZE, AVATAR_SIZE);

                if (!overlapsSomething(r)) {
                    chosenX = x;
                    chosenY = y;
                    placed = true;
                    break;
                }
                attempts++;
            }

            if (placed) {
                Avatar a = new AntAgent(chosenX, chosenY, AVATAR_SIZE); // This chooses if we add AntAgent or RobotAgent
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


    // <---------------- Adding collectibles on the map ----------------->
    private void scatterCollectibles(int canvasWidth, int canvasHeight, List<Collectible> toSpawn) {
        for (Collectible item : toSpawn) {
            int attempts = 0;
            while (attempts < 1000) {
                int w = item.getWidth();
                int h = item.getHeight();
                int x = rng.nextInt(canvasWidth - w);
                int y = rng.nextInt(canvasHeight - h);
                item.setPosition(x, y);
                Rectangle candidate = new Rectangle(x, y, w, h);

                boolean blocked = obstacles.stream()
                    .filter(o -> o instanceof StaticRectObstacle
                        || o instanceof Door
                        || o instanceof Home
                        || o instanceof FloorButton)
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


    // <------------------------- Map reset ----------------------------->
    public void resetMap() {
        pheromoneGrid.clearAll();

        // remove all collectibles
        obstacles.removeIf(o -> {
            if (o instanceof Collectible) {
                spatialGrid.removeObstacle(o);
                return true;
            }
            return false;
        });

        // reset home counter
        Home home = (Home) obstacles.stream().filter(o -> o instanceof Home).findFirst().orElse(null);
        if (home != null) home.resetCollected();

        for (Avatar a : avatars) {
            spatialGrid.removeAvatar(a);
        }
        avatars.clear();
        scatterAvatarsToNonOverlapping(canvasWidth, canvasHeight);
        setMovementStrategy(currentStrategyFactory);
    }

    public boolean isWin() {
        Home home = (Home) obstacles
            .stream()
            .filter(o -> o instanceof Home)
            .findFirst()
            .orElse(null);

        return home != null && home.isComplete();
    }


    // <------------------------ User input ----------------------------->
    public void onKeyPressed(int keyCode) {
        for (Avatar a : avatars) {
            if (a.getStrategy() instanceof UserInputStrategy u) u.keyPressed(keyCode);
        }
    }

    public void onKeyReleased(int keyCode) {
        for (Avatar a : avatars) {
            if (a.getStrategy() instanceof UserInputStrategy u) u.keyReleased(keyCode);
        }
    }

    public void setAllCrateActions(CrateAction action) {
        for (Avatar a : avatars) {
            a.setCrateAction(action);
            // System.out.println(a.getClass().getSimpleName() + " -> " + a.getCrateAction());
        }
    }


    // <-------------------- Environment interface ------------------->
    @Override
    public int getCanvasWidth() {
        return canvasWidth;
    }

    @Override
    public int getCanvasHeight() {
        return canvasHeight;
    }

    @Override
    public List<Obstacle> getObstaclesNear(int cx, int cy, int range) {
        Rectangle search = new Rectangle(cx - range, cy - range, 2 * range, 2 * range);
        return spatialGrid.getNearbyObstacles(search)
            .stream()
            .filter(o -> {
                Rectangle r = o.getCollisionBounds();

                int closestX = Math.max(r.x, Math.min(cx, r.x + r.width));
                int closestY = Math.max(r.y, Math.min(cy, r.y + r.height));

                int dx = cx - closestX;
                int dy = cy - closestY;

                return dx * dx + dy * dy <= range * range;
            })
            .toList();
    }

    @Override
    public List<Avatar> getAvatarsNear(int cx, int cy, int range) {
        Rectangle search = new Rectangle(cx - range, cy - range, 2 * range, 2 * range);
        return spatialGrid.getNearbyAvatars(search)
            .stream()
            .filter(a -> {
                Rectangle r = a.getBounds();

                int closestX = Math.max(r.x, Math.min(cx, r.x + r.width));
                int closestY = Math.max(r.y, Math.min(cy, r.y + r.height));

                int dx = cx - closestX;
                int dy = cy - closestY;

                return dx * dx + dy * dy <= range * range;
            })
            .toList();
    }

    @Override
    public double samplePheromone(PheromoneType type, double worldX, double worldY) {
        return pheromoneGrid.sample(type, worldX, worldY);
    }

    @Override
    public void depositPheromone(PheromoneType type, double worldX, double worldY, double amount) {
        pheromoneGrid.deposit(type, worldX, worldY, amount);
    }
}

package simulator.ui;

import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.obstacles.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.Consumer;

public class GamePanel extends JPanel implements ActionListener {
    // The view should only read from GameModel
    private final GameModel model;
    private final Timer gameLoopTimer;

    private boolean isPlacingObs = false;
    private Obstacle pendingObs = null;
    private boolean previewValid = false;
    private int previewX, previewY;

    private Consumer<Obstacle> onObstaclePlaced;

    private Runnable onWin;

    private Runnable onSpatialMemoryViewerTick;


    public GamePanel(GameModel model) {
        setBackground(new Color(60, 60, 60));
        setFocusable(true);

        gameLoopTimer = new Timer(16, this);
        this.model = model;

        // mouse click = place obstacle
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {

                if (SwingUtilities.isRightMouseButton(e)) {
                    resetPlacement();
                    return;
                }

                if (isPlacingObs && previewValid) {
                    Obstacle placed = pendingObs;
                    model.addObstacle(pendingObs);
                    resetPlacement();

                    if (onObstaclePlaced != null) {
                        onObstaclePlaced.accept(placed);
                    }
                }
            }
        });

        // ESC to cancel
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "cancel");

        getActionMap().put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                isPlacingObs = false;
                repaint();
            }
        });

        // R to rotate door
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("R"), "rotateDoor");

        getActionMap().put("rotateDoor", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isPlacingObs && pendingObs instanceof Door door) {
                    door.rotatePivot();
                    repaint();
                }
            }
        });

        // mouse move = preview update
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (!isPlacingObs) return;

                previewX = e.getX();
                previewY = e.getY();
                pendingObs.setPosition(previewX, previewY);

                validatePreview();
                repaint();
            }
        });

        // user input to move agents
        setupWASD();

        // crate action keys
        setupCrateActionKeys();
    }


    public void start() { if (!gameLoopTimer.isRunning()) gameLoopTimer.start(); }

    public void stop() { if (gameLoopTimer.isRunning()) gameLoopTimer.stop(); }

    public void startStaticPlacement(int w, int h) {
        Obstacle obs = model.createStaticObstacle(0, 0, w, h);
        if (obs == null) return;
        isPlacingObs = true;
        pendingObs = obs;
    }

    public void startDoorPlacement() {
        Obstacle door = model.createDoor(0, 0);
        if (door == null) return;
        isPlacingObs = true;
        pendingObs = door;
    }

    public void startButtonPlacement() {
        Obstacle button = model.createButton(0, 0);
        if (button == null) return;
        isPlacingObs = true;
        pendingObs = button;
    }

    public void resetPlacement() {
        isPlacingObs = false;
        pendingObs = null;
        repaint();
    }

    private void validatePreview() {
        previewValid = true;
        Rectangle r = pendingObs.getPlacementBounds();

        if (r.x < 0 || r.y < 0 ||
            r.x + r.width > getWidth() ||
            r.y + r.height > getHeight()) {
            previewValid = false;
            return;
        }

        for (Obstacle o : model.getObstacles()) {
            if (o.getPlacementBounds().intersects(r)) {
                previewValid = false;
                return;
            }
        }

        for (Avatar a : model.getAvatars()) {
            int radius = a.getRadius();
            int cx = a.getX() + radius;
            int cy = a.getY() + radius;

            double closestX = Math.max(r.x, Math.min(cx, r.x + r.width));
            double closestY = Math.max(r.y, Math.min(cy, r.y + r.height));

            double dx = cx - closestX;
            double dy = cy - closestY;

            if (dx * dx + dy * dy <= radius * radius) {
                previewValid = false;
                return;
            }
        }
    }


    @Override
    public void actionPerformed(ActionEvent e) {
        model.update(getWidth(), getHeight());
        repaint();

        if (onSpatialMemoryViewerTick != null) onSpatialMemoryViewerTick.run();

        if (model.isWin()) {
            onWin.run();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        List<Obstacle> obstacles = model.getObstacles();
        List<Avatar> avatars = model.getAvatars();

        for (Obstacle obs : obstacles) obs.draw(g);
        for (Avatar avatar : avatars)  avatar.draw(g);
        g.setColor(Color.WHITE);
        g.drawString("Obstacles: " + obstacles.size() +
            " | Running: " + (gameLoopTimer.isRunning() ? "Yes" : "No"), 10, 15);

        if (isPlacingObs && pendingObs != null) {
            Graphics2D g2 = (Graphics2D) g.create();

            pendingObs.drawPreview(g2, previewValid);

            g2.dispose();
        }
    }


    // <--------------- Placing at max 3 doors -------------->
    public void setOnObstaclePlaced(Consumer<Obstacle> callback) {
        this.onObstaclePlaced = callback;
    }


    // <------------------ Check win -------------------->
    public void setOnWin(Runnable onWin) {
        this.onWin = onWin;
    }


    // <------------------ Debug viewer refresh -------------------->
    public void setOnSpatialMemoryViewerTick(Runnable onSpatialMemoryViewerTick) {
        this.onSpatialMemoryViewerTick = onSpatialMemoryViewerTick;
    }


    // <--------------- Methods for WASD -------------------->
    private void setupWASD() {
        bindKey("W", "released W", "moveUp", "moveUpStop", KeyEvent.VK_W);
        bindKey("A", "released A", "moveLeft", "moveLeftStop", KeyEvent.VK_A);
        bindKey("S", "released S", "moveDown", "moveDownStop", KeyEvent.VK_S);
        bindKey("D", "released D", "moveRight", "moveRightStop", KeyEvent.VK_D);
    }

    private void bindKey(String press, String release, String pressAction, String releaseAction, int keyCode) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(press), pressAction);
        getActionMap().put(pressAction, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                model.onKeyPressed(keyCode);
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(release), releaseAction);
        getActionMap().put(releaseAction, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                model.onKeyReleased(keyCode);
            }
        });
    }

    private void setupCrateActionKeys() {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("M"), "setCrateMove");
        getActionMap().put("setCrateMove", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                model.setAllCrateActions(CrateAction.MOVE);
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("P"), "setCratePull");
        getActionMap().put("setCratePull", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                model.setAllCrateActions(CrateAction.PULL);
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("O"), "setCratePush");
        getActionMap().put("setCratePush", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                model.setAllCrateActions(CrateAction.PUSH);
            }
        });
    }
}
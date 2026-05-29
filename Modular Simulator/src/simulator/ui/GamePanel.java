package simulator.ui;

import simulator.avatars.RobotAgent;
import simulator.core.RandomMotionGameModular;
import simulator.movement.MovementStrategy;
import simulator.movement.RandomWalkStrategy;
import simulator.obstacles.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.Timer;

public class GamePanel extends JPanel implements ActionListener {
    private RandomMotionGameModular parent;

    private final int NUM_AVATARS = 12;
    private final int AVATAR_SIZE = 50;

    private final RobotAgent[] avatars;
    private final java.util.List<Obstacle> obstacles;

    private MovementStrategy movementStrategy = new RandomWalkStrategy();
    private final Timer timer;
    private final Random rng = new Random();

    private static final int DEFAULT_W = 900;
    private static final int DEFAULT_H = 600;


    public GamePanel(RandomMotionGameModular parent) {


        // <------ Add feature to cancel the obstacle placement with right click or ESC ------>
        this.parent = parent;

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {

                if (SwingUtilities.isRightMouseButton(e)) {
                    parent.setPlacingStaticObstacle(false);
                    return;
                }

                if (parent.isPlacingStaticObstacle()) {
                    int x = e.getX();
                    int y = e.getY();

                    int w = Integer.parseInt(parent.getWidthField().getText());
                    int h = Integer.parseInt(parent.getHeightField().getText());

                    addStaticObstacle(x, y, w, h);

                    parent.setPlacingStaticObstacle(false);
                }
            }
        });

        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke("ESCAPE"), "cancel"
        );

        getActionMap().put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                parent.setPlacingStaticObstacle(false);
            }
        });
        // <---------------------------------------------------------------------------------->


        setBackground(new Color(60, 60, 60));

        avatars = new RobotAgent[NUM_AVATARS];
        obstacles = new ArrayList<>();

        // Place avatars randomly
        for (int i = 0; i < NUM_AVATARS; i++) {
            int x = rng.nextInt(Math.max(1, getPlayWidth() - AVATAR_SIZE));
            int y = rng.nextInt(Math.max(1, getPlayHeight() - AVATAR_SIZE));
            avatars[i] = new RobotAgent(x, y, AVATAR_SIZE,"/RobotAgent.png");
        }

        // Default obstacles
        obstacles.add(new StaticRectObstacle(200, 150, 100, 200, new Color(180, 180, 180)));
        obstacles.add(new StaticRectObstacle(550, 300, 160, 100, new Color(150, 150, 150)));
        obstacles.add(new MovingRectObstacle(350, 60, 90, 80, 3, 2, new Color(200, 160, 160)));

        // Ensure starting state has no overlaps
        scatterAvatarsToNonOverlapping();

        timer = new Timer(16, this); // ~60 FPS
    }

    private void scatterAvatarsToNonOverlapping() {
        for (int i = 0; i < avatars.length; i++) {
            RobotAgent a = avatars[i];
            int attempts = 0;
            while (overlapsSomething(a.getBounds(), i)) {
                int x = rng.nextInt(Math.max(1, getPlayWidth() - AVATAR_SIZE));
                int y = rng.nextInt(Math.max(1, getPlayHeight() - AVATAR_SIZE));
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

    public void setMovementStrategy(MovementStrategy strategy) {
        this.movementStrategy = strategy;
    }

    public void start() { if (!timer.isRunning()) timer.start(); }
    public void stop()  { if (timer.isRunning()) timer.stop(); }

    public void clearObstacles() {
        obstacles.clear();
        repaint();
    }

    public void addStaticObstacle(int x, int y, int w, int h) {
        Color c = new Color(160 + rng.nextInt(90), 160 + rng.nextInt(90), 160 + rng.nextInt(90));
        obstacles.add(new StaticRectObstacle(x, y, w, h, c));
    }

    public void addRandomMovingObstacle() {
        int w = 60 + rng.nextInt(80);
        int h = 40 + rng.nextInt(70);
        int x = rng.nextInt(Math.max(1, getPlayWidth()  - w));
        int y = rng.nextInt(Math.max(1, getPlayHeight() - h));
        int vx = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));
        int vy = rng.nextBoolean() ? (2 + rng.nextInt(3)) : -(2 + rng.nextInt(3));
        Color c = new Color(200, 170 + rng.nextInt(70), 170 + rng.nextInt(70));
        obstacles.add(new MovingRectObstacle(x, y, w, h, vx, vy, c));
    }

    private int getPlayWidth()  { return Math.max(1, getWidth()  == 0 ? DEFAULT_W : getWidth()); }
    private int getPlayHeight() { return Math.max(1, getHeight() == 0 ? DEFAULT_H : getHeight()); }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        for (Obstacle obs : obstacles) obs.draw(g);
        for (RobotAgent avatar : avatars)  avatar.draw(g);
        g.setColor(Color.WHITE);
        g.drawString("Obstacles: " + obstacles.size() +
                     " | Strategy: " + (movementStrategy != null ? movementStrategy.name() : "None") +
                     " | Running: " + (timer.isRunning() ? "Yes" : "No"), 10, 15);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        final int W = getPlayWidth();
        final int H = getPlayHeight();

        // Update dynamic obstacles first (avatar-safe)
        for (Obstacle obs : obstacles) {
            obs.update(W, H, java.util.Arrays.asList(avatars));
        }

        // Move avatars with per-pixel collision safety
        for (int i = 0; i < avatars.length; i++) {
            avatars[i].step(movementStrategy, W, H, obstacles, avatars, i, new Random(rng.nextLong()));
        }

        repaint();
    }
}

package simulator.ui;

import simulator.avatars.Avatar;
import simulator.movement.MovementStrategy;
import simulator.obstacles.Obstacle;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;

public class GamePanel extends JPanel implements ActionListener {

    // The view should only read from GameModel
    private final GameModel model;
    private final Timer timer;

    private boolean isPlacing;
    private int previewX, previewY;
    private int previewW, previewH;
    private boolean previewValid;


    public GamePanel(GameModel model) {
        setBackground(new Color(60, 60, 60));
        setFocusable(true);

        timer = new Timer(16, this);

        this.model = model;

        // mouse click = place obstacle
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {

                if (SwingUtilities.isRightMouseButton(e)) {
                    isPlacing = false;
                    repaint();
                    return;
                }

                if (isPlacing && previewValid) {
                    model.addStaticObstacle(previewX, previewY, previewW, previewH);
                    isPlacing = false;

                    repaint();
                }
            }
        });

        // ESC cancel
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke("ESCAPE"), "cancel"
        );

        getActionMap().put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                isPlacing = false;
                repaint();
            }
        });

        // mouse move = preview update
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (!isPlacing) return;

                previewX = e.getX();
                previewY = e.getY();

                validatePreview();
                repaint();
            }
        });
    }

    public void start() {
        if (!timer.isRunning()) timer.start();
    }

    public void stop() {
        if (timer.isRunning()) timer.stop();
    }

    public void startStaticPlacement(int w, int h) {
        isPlacing = true;
        previewW = w;
        previewH = h;
    }

    private void validatePreview() {
        previewValid = true;

        if (previewX < 0 || previewY < 0 ||
            previewX + previewW > getWidth() ||
            previewY + previewH > getHeight()) {

            previewValid = false;
            return;
        }

        Rectangle r = new Rectangle(previewX, previewY, previewW, previewH);

        for (Obstacle o : model.getNearbyObstacles(r)) {
            if (o.getBounds().intersects(r)) {
                previewValid = false;
                return;
            }
        }

        for (Avatar a : model.getNearbyAvatars(r)) {
            int radius = a.getRadius();
            int cx = a.getX() + radius;
            int cy = a.getY() + radius;

            double closestX = Math.max(previewX, Math.min(cx, previewX + previewW));
            double closestY = Math.max(previewY, Math.min(cy, previewY + previewH));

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

    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        List<Obstacle> obstacles = model.getObstacles();
        List<Avatar> avatars = model.getAvatars();
        MovementStrategy movementStrategy = model.getMovementStrategy();

        for (Obstacle obs : obstacles) obs.draw(g);
        for (Avatar avatar : avatars)  avatar.draw(g);
        g.setColor(Color.WHITE);
        g.drawString("Obstacles: " + obstacles.size() +
            " | Strategy: " + (movementStrategy != null ? movementStrategy.name() : "None") +
            " | Running: " + (timer.isRunning() ? "Yes" : "No"), 10, 15);

        if (isPlacing) {
            Graphics2D g2 = (Graphics2D) g.create();

            if (previewValid) {
                g2.setColor(new Color(0, 255, 0, 120));
            } else {
                g2.setColor(new Color(255, 0, 0, 120));
            }

            g2.fillRect(previewX, previewY, previewW, previewH);

            g2.dispose();
        }
    }
}
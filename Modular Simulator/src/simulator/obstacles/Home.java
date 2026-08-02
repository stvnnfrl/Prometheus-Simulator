package simulator.obstacles;

import simulator.avatars.Avatar;
import simulator.pheromone.PheromoneEmitting;
import simulator.pheromone.PheromoneType;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Home implements Obstacle, PheromoneEmitting {
    private final Image sprite;

    private int x, y;
    private final int HOME_SIZE = 128;

    private int collected = 0;
    private int totalCollectibles = 0;

    private static final double BEACON_STRENGTH = 8.0;


    public Home(int x, int y) {
        this.x = x;
        this.y = y;
        this.sprite = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Home.png"))).getImage();
    }

    // <------------------------ Collectible-related methods ------------------------->
    public void setTotalCollectible(int total) {
        this.totalCollectibles = total;
    }

    public boolean isComplete() {
        return totalCollectibles > 0 && collected >= totalCollectibles;
    }

    public void resetCollected() {
        collected = 0;
        totalCollectibles = 0;
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        for (Avatar a : avatars) {
            if (getPlacementBounds().intersects(a.getBounds()) && a.isCarryingItem()) {
               Collectible item = a.deposit();
               if (item != null) {
                   item.markDelivered();
               }
            }
        }

        for (Obstacle o : obstacles) {
            if (o instanceof Collectible c) {
                int p = c.consumeProgress();
                collected += p;
            }
        }
    }

    @Override
    public boolean blocksAvatarMovement() {
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() {
        return new Rectangle(x, y, HOME_SIZE, HOME_SIZE);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, HOME_SIZE, HOME_SIZE);
    }

    @Override
    public void draw(Graphics g) {
        g.drawImage(sprite, x, y, HOME_SIZE, HOME_SIZE, null);

        // Add a border
        Graphics2D g2d = (Graphics2D) g;
        float[] dash = {6f, 4f};
        g2d.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, dash, 0));
        g2d.setColor(new Color(255, 200, 50));
        g2d.drawRect(x, y, HOME_SIZE, HOME_SIZE);

        g2d.setStroke(new BasicStroke(1f));

        // Add label
        String label = collected + "/" + totalCollectibles;

        FontMetrics fm = g.getFontMetrics();
        int labelW = fm.stringWidth(label) + 12;
        int labelH = fm.getHeight() + 4;
        int labelX = x + (HOME_SIZE - labelW) / 2;
        int labelY = y  - labelH - 4;

        g2d.setColor(new Color(0, 0, 0, 160));  // semi-transparent bg
        g2d.fillRoundRect(labelX, labelY, labelW, labelH, 8, 8);

        g2d.setColor(new Color(255, 220, 50));  // gold text
        g.drawString(label, labelX + 6, labelY + fm.getAscent() + 2);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, HOME_SIZE, HOME_SIZE);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.fillRect(x, y, HOME_SIZE, HOME_SIZE);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }


    // <-------------------- Sensor methods ----------------------->
    @Override
    public boolean blocksLidarSensor() { return true; }

    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        double x_min = x;
        double x_max = x + HOME_SIZE;
        double y_min = y;
        double y_max = y + HOME_SIZE;

        double t_enter_x = Double.NEGATIVE_INFINITY;
        double t_exit_x  = Double.POSITIVE_INFINITY;

        if (Math.abs(direction_x) < 1e-9) {
            if (origin_x < x_min || origin_x > x_max) {
                return -1;
            }
        } else {
            double tx1 = (x_min - origin_x) / direction_x;
            double tx2 = (x_max - origin_x) / direction_x;
            t_enter_x = Math.min(tx1, tx2);
            t_exit_x  = Math.max(tx1, tx2);
        }

        double t_enter_y = Double.NEGATIVE_INFINITY;
        double t_exit_y  = Double.POSITIVE_INFINITY;

        if (Math.abs(direction_y) < 1e-9) {
            if (origin_y < y_min || origin_y > y_max) {
                return -1;
            }
        } else {
            double ty1 = (y_min - origin_y) / direction_y;
            double ty2 = (y_max - origin_y) / direction_y;
            t_enter_y = Math.min(ty1, ty2);
            t_exit_y  = Math.max(ty1, ty2);
        }

        double t_enter = Math.max(t_enter_x, t_enter_y);
        double t_exit  = Math.min(t_exit_x,  t_exit_y);

        if (t_exit < 0 || t_enter > t_exit) {
            return -1;
        }

        if (t_enter < 0) return (float) t_exit;

        return (float) t_enter;
    }

    // <------------------------ Pheromone methods ------------------------->
    @Override
    public PheromoneDeposit pendingDeposit() {
        return new PheromoneDeposit(PheromoneType.HOME_TRAIL, BEACON_STRENGTH);
    }
}

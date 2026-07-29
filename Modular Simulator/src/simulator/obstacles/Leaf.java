package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Leaf implements Collectible {
    private final Image[] stages = new Image[5];

    private int x, y;
    private final int LEAF_SIZE = 80;


    public static final int MAX_HP = 20;

    private int hp = 20;                    // controls draw/update visibility
    private boolean fullyDelivered = false; // controls isFullyCollected (removal from list)
    private int pendingProgress = 0;

    public Leaf(int x, int y) {
        this.x = x;
        this.y = y;
        this.stages[0] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Leaf.png"))).getImage();
        this.stages[1] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten1.png"))).getImage();
        this.stages[2] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten2.png"))).getImage();
        this.stages[3] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten3.png"))).getImage();
        this.stages[4] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten4.png"))).getImage();
    }

    public void bite() {
        if (hp > 0) {
            hp--;
        }
    }


    @Override
    public boolean isFullyCollected() { return fullyDelivered && pendingProgress == 0; }

    public Image getCurrentSprite() {
        if (hp <= 0) { return null; }
        return stages[(MAX_HP - hp) / (MAX_HP / stages.length)];
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (isFullyCollected()) return;

        for (Avatar a : avatars) {
            if (getPlacementBounds().intersects(a.getBounds()) && !a.isCarryingItem() && a.wantsToCollect(this)) {
                a.pickUp(this);
                bite();
                break;
            }
        }
    }


    @Override
    public boolean blocksAvatarMovement() {
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() {
        return new Rectangle(x, y, LEAF_SIZE, LEAF_SIZE);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, LEAF_SIZE, LEAF_SIZE);
    }

    @Override
    public void draw(Graphics g) {
        if (hp <= 0) return;
        g.drawImage(getCurrentSprite(), x, y, LEAF_SIZE, LEAF_SIZE, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, LEAF_SIZE, LEAF_SIZE);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, LEAF_SIZE, LEAF_SIZE);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public int getWidth() { return this.LEAF_SIZE; }

    @Override
    public int getHeight() { return this.LEAF_SIZE; }


    // <-------------- Send progress points to Home -------------->
    @Override
    public void markDelivered() {
        pendingProgress = 1;
        if (hp <= 0) fullyDelivered = true;
    }

    @Override
    public int consumeProgress() {
        int p = pendingProgress;
        pendingProgress = 0;
        return p;
    }


    // <-------------------- Sensor methods ----------------------->
    @Override
    public boolean blocksLidarSensor() { return false; }

    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        double x_min = x;
        double x_max = x + LEAF_SIZE;
        double y_min = y;
        double y_max = y + LEAF_SIZE;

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
}

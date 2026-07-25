package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Battery implements Collectible {
    private final Image sprite;

    private int x, y;
    private final int BATTERY_W = 30;
    private final int BATTERY_H = 20;

    private boolean pickedUp = false; // controls draw/update visibility
    private boolean delivered = false; // controls isFullyCollected (removal from list)
    private int pendingProgress = 0;

    public Battery(int x, int y) {
        this.x = x;
        this.y = y;
        this.sprite = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Battery.png"))).getImage();
    }

    @Override
    public boolean isFullyCollected() { return delivered && pendingProgress == 0; }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (pickedUp) return;

        for (Avatar a : avatars) {
            if (getPlacementBounds().intersects(a.getBounds()) && !a.isCarryingItem() && a.wantsToCollect(this)) {
                a.pickUp(this);
                pickedUp = true;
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
        return new Rectangle(x, y, BATTERY_W, BATTERY_H);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, BATTERY_W, BATTERY_H);
    }

    @Override
    public void draw(Graphics g) {
        if (pickedUp) return;
        g.drawImage(sprite, x, y, BATTERY_W, BATTERY_H, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, BATTERY_W, BATTERY_H);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, BATTERY_W, BATTERY_H);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public int getWidth() {
        return this.BATTERY_W;
    }

    @Override
    public int getHeight() {
        return this.BATTERY_H;
    }

    // <-------------- Send progress points to Home -------------->
    public void markDelivered() {
        if (!delivered) {
            delivered = true;
            pendingProgress = 1;
        }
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
        double x_max = x + BATTERY_W;
        double y_min = y;
        double y_max = y + BATTERY_H;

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

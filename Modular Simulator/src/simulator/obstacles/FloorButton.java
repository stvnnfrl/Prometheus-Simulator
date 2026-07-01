package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class FloorButton implements Obstacle {
    private final Image buttonImage;
    private final int BUTTON_SIZE = 30;
    private int x, y;

    Door linkedDoor;

    // Add a timer to the door closing mechanism
    private int closeCountdown = 0;
    private static final int CLOSE_DELAY = 5 * 60; // 5 seconds at 60 fps

    public FloorButton(String imagePath, int x, int y, Door linkedDoor) {
        this.x = x;
        this.y = y;

        this.buttonImage = new ImageIcon(Objects.requireNonNull(getClass().getResource(imagePath))).getImage();
        this.linkedDoor = linkedDoor;
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (linkedDoor == null) return;

        boolean pressedOnButton = false, blockedAtDoor = false;

        for (Avatar a : avatars) {
            Rectangle bounds = a.getBounds();
            if (getPlacementBounds().intersects(bounds)) pressedOnButton = true;
            if (linkedDoor.getPlacementBounds().intersects(bounds)) blockedAtDoor = true;
            if (pressedOnButton && blockedAtDoor) break; // early exit
        }

        if (pressedOnButton) {
            closeCountdown = CLOSE_DELAY;
            if (!blockedAtDoor) linkedDoor.open();
        } else {
            if (closeCountdown > 0) {
                closeCountdown--;
            } else if (!blockedAtDoor) {
                linkedDoor.close();
            }
        }
        // if blocked, do nothing — retry next frame
    }

    @Override
    public boolean blocksAvatarMovement() {
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() {
        return new Rectangle(x, y, BUTTON_SIZE, BUTTON_SIZE);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, BUTTON_SIZE, BUTTON_SIZE);
    }

    @Override
    public void draw(Graphics g) {
        g.drawImage(buttonImage, x, y, BUTTON_SIZE, BUTTON_SIZE, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, BUTTON_SIZE, BUTTON_SIZE);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, BUTTON_SIZE, BUTTON_SIZE);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }


    // <-------------------- Sensor methods ----------------------->
    public float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y) {
        double x_min = x;
        double x_max = x + BUTTON_SIZE;
        double y_min = y;
        double y_max = y + BUTTON_SIZE;

        double tx1, tx2;

        if (Math.abs(direction_x) < 1e-9) {
            tx1 = Double.NEGATIVE_INFINITY;
            tx2 = Double.POSITIVE_INFINITY;
        } else {
            tx1 = (x_min - origin_x) / direction_x;
            tx2 = (x_max - origin_x) / direction_x;
        }

        double ty1, ty2;

        if (Math.abs(direction_y) < 1e-9) {
            ty1 = Double.NEGATIVE_INFINITY;
            ty2 = Double.POSITIVE_INFINITY;
        } else {
            ty1 = (y_min - origin_y) / direction_y;
            ty2 = (y_max - origin_y) / direction_y;
        }

        double t_enter_x = Math.min(tx1, tx2);
        double t_exit_x  = Math.max(tx1, tx2);

        double t_enter_y = Math.min(ty1, ty2);
        double t_exit_y  = Math.max(ty1, ty2);

        double t_enter = Math.max(t_enter_x, t_enter_y);
        double t_exit  = Math.min(t_exit_x,  t_exit_y);

        if (t_exit < 0 || t_enter > t_exit) {
            return -1;
        }

        if (t_enter < 0) return (float) t_exit;

        return (float) t_enter;
    }
}

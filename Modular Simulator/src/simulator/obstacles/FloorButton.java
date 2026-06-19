package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class FloorButton implements Obstacle {
    private final Image buttonImage;
    private final int BUTTON_W = 30;
    private final int BUTTON_H = 30;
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
        return new Rectangle(x, y, BUTTON_W, BUTTON_H);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, BUTTON_W, BUTTON_H);
    }

    @Override
    public void draw(Graphics g) {
        g.drawImage(buttonImage, x, y, BUTTON_W, BUTTON_H, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, BUTTON_W, BUTTON_H);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, BUTTON_W, BUTTON_H);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }
}

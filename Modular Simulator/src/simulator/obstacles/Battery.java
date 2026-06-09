package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Battery implements Collectible {
    private boolean isCollected = false;

    private final Image sprite;

    private int x, y;
    private final int BATTERY_W = 30;
    private final int BATTERY_H = 20;


    public Battery(int x, int y) {
        this.x = x;
        this.y = y;
        this.sprite = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Battery.png"))).getImage();
    }

    @Override
    public boolean isCollected() {
        return isCollected;
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars) {
        if (isCollected) return;

        for (Avatar a : avatars) {
            if (getPlacementBounds().intersects(a.getBounds()) && !a.isCarryingItem()) {
                a.pickUp(this);
                isCollected = true;
                break;
            }
        }
    }

    @Override
    public Rectangle getCollisionBounds() {
        return new Rectangle(x, y, 0, 0);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, BATTERY_W, BATTERY_H);
    }

    @Override
    public void draw(Graphics g) {
        if (isCollected) return;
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
}

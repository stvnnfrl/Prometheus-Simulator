package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Leaf implements Collectible {
    private final Image sprite;

    private int x, y;
    private final int LEAF_W = 20;
    private final int LEAF_H = 20;

    private boolean isCollected = false;

    public Leaf(int x, int y) {
        this.x = x;
        this.y = y;
        this.sprite = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Leaf.png"))).getImage();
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
        return new Rectangle(x, y, LEAF_W, LEAF_H);
    }

    @Override
    public void draw(Graphics g) {
        if (isCollected) return;
        g.drawImage(sprite, x, y, LEAF_W, LEAF_H, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, LEAF_W, LEAF_H);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, LEAF_W, LEAF_H);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public int getWidth() { return this.LEAF_W; }

    @Override
    public int getHeight() { return this.LEAF_H; }
}

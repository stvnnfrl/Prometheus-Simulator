package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Home implements Obstacle {
    private final Image sprite;

    private int x, y;
    private final int HOME_W = 128;
    private final int HOME_H = 128;

    private int collected = 0;
    private int totalCollectibles = 0;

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
        return new Rectangle(x, y, HOME_W, HOME_H);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, HOME_W, HOME_H);
    }

    @Override
    public void draw(Graphics g) {
        g.drawImage(sprite, x, y, HOME_W, HOME_H, null);

        // Add a border
        Graphics2D g2d = (Graphics2D) g;
        float[] dash = {6f, 4f};
        g2d.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, dash, 0));
        g2d.setColor(new Color(255, 200, 50));
        g2d.drawRect(x, y, HOME_W, HOME_H);

        g2d.setStroke(new BasicStroke(1f));

        // Add label
        String label = collected + "/" + totalCollectibles;

        FontMetrics fm = g.getFontMetrics();
        int labelW = fm.stringWidth(label) + 12;
        int labelH = fm.getHeight() + 4;
        int labelX = x + (HOME_W - labelW) / 2;
        int labelY = y  - labelH - 4;

        g2d.setColor(new Color(0, 0, 0, 160));  // semi-transparent bg
        g2d.fillRoundRect(labelX, labelY, labelW, labelH, 8, 8);

        g2d.setColor(new Color(255, 220, 50));  // gold text
        g.drawString(label, labelX + 6, labelY + fm.getAscent() + 2);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, HOME_W, HOME_H);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.fillRect(x, y, HOME_W, HOME_H);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }
}

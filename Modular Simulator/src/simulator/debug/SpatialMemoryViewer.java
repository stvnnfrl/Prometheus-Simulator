package simulator.debug;

import simulator.avatars.Avatar;
import simulator.memory.SpatialMemory;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Single debug window with one tab per avatar. Each tab renders that avatar's
 * SpatialMemory belief-grid at the same scale/origin as the real GamePanel,
 * so the overlay lines up with where the avatar actually is on screen.
 *
 * Usage: construct once after avatars exist, call show(), then call refresh()
 * once per sim tick from wherever GameModel already ticks.
 */
public class SpatialMemoryViewer extends JFrame {
    private final int canvasWidth;
    private final int canvasHeight;

    public SpatialMemoryViewer(List<Avatar> avatars, int canvasWidth, int canvasHeight) {
        super("Spatial Memory Debugger");

        this.canvasWidth = canvasWidth;
        this.canvasHeight = canvasHeight;

        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(canvasWidth + 16, canvasHeight + 60);
        setLocationByPlatform(true);

        rebuild(avatars);
    }

    public void rebuild(List<Avatar> avatars) {
        JTabbedPane tabs = new JTabbedPane();

        for (int i = 0; i < avatars.size(); i++) {
            Avatar avatar = avatars.get(i);
            SpatialMemoryPanel panel = new SpatialMemoryPanel(avatar, canvasWidth, canvasHeight);
            tabs.addTab("Avatar " + i, panel);
        }

        setContentPane(tabs);
        revalidate();
        repaint();
    }


    public void refresh() {
        for (Component c : getContentPane().getComponents()) {
            c.repaint();
        }
    }

    // <---------------- Panel for each avatar ------------------>
    private static class SpatialMemoryPanel extends JPanel {
        private final Avatar avatar;
        private final SpatialMemory spatial;

        private static final Color INFLATION_COLOR = new Color(255, 140, 0, 180);
        private static final Color DYNAMIC_COLOR = new Color(255, 0, 255, 110);

        SpatialMemoryPanel(Avatar avatar, int canvasWidth, int canvasHeight) {
            this.avatar = avatar;
            this.spatial = avatar.getSpatialMemoryDebugging();

            setPreferredSize(new Dimension(canvasWidth, canvasHeight));
            setBackground(Color.DARK_GRAY);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            if (spatial == null) {
                g.setColor(Color.WHITE);
                g.drawString("No SpatialMemory on this avatar", 10, 20);
                return;
            }

            int cellSize = spatial.getCellSize();

            Graphics2D g2 = (Graphics2D) g.create();

            // Inflation margin (static obstacles), painted first so real
            // staticGrid states (BLOCKED/FREE) still win wherever they overlap.
            g2.setColor(INFLATION_COLOR);
            for (int[] cell : spatial.getInflatedCells()) {
                g2.fillRect(cell[0] * cellSize, cell[1] * cellSize, cellSize, cellSize);
            }

            /*// Dynamic layer: other avatars' believed cells THIS TICK
            g2.setColor(DYNAMIC_COLOR);
            for (int[] cell : spatial.getDynamicCells()) {
                g2.fillRect(cell[0] * cellSize, cell[1] * cellSize, cellSize, cellSize);
            }*/

            for (SpatialMemory.CellEntry e : spatial.getKnownCells()) {
                int drawX = e.gx() * cellSize;
                int drawY = e.gy() * cellSize;
                g2.setColor(colorFor(e.state()));
                g2.fillRect(drawX, drawY, cellSize, cellSize);
            }

            for (SpatialMemory.CellEntry e : spatial.getKnownCells()) {
                int drawX = e.gx() * cellSize;
                int drawY = e.gy() * cellSize;
                g2.setColor(colorFor(e.state()));
                g2.fillRect(drawX, drawY, cellSize, cellSize);
            }

            // Grid lines, same real-pixel frame
            g2.setColor(new Color(255, 255, 255, 25));
            for (int x = 0; x < getWidth(); x += cellSize) g2.drawLine(x, 0, x, getHeight());
            for (int y = 0; y < getHeight(); y += cellSize) g2.drawLine(0, y, getWidth(), y);

            // Avatar's believed current cell, highlighted
            int curGx = spatial.getCurrentGx();
            int curGy = spatial.getCurrentGy();
            g2.setColor(Color.CYAN);
            g2.fillRect(curGx * cellSize, curGy * cellSize, cellSize, cellSize);

            // Avatar's real on-screen position/size, so you can see sensed-vs-actual drift.
            g2.setColor(Color.BLUE);
            g2.drawOval(avatar.getX(), avatar.getY(), avatar.getSize(), avatar.getSize());

            g2.dispose();
        }

        private Color colorFor(SpatialMemory.CellState state) {
            return switch (state) {
                case UNKNOWN -> new Color(64, 64, 64, 160);
                case FREE -> new Color(255, 255, 255, 160);
                case BLOCKED -> Color.RED;
            };
        }
    }
}
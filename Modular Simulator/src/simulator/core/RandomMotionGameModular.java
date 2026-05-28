package simulator.core;

import simulator.movement.*;
import simulator.ui.GamePanel;

import javax.swing.*;
import java.awt.*;

public class RandomMotionGameModular extends JFrame {

    public RandomMotionGameModular() {
        setTitle("Random Motion Game — Modular Movement + Dynamic Obstacles");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        GamePanel gamePanel = new GamePanel();
        gamePanel.setPreferredSize(new Dimension(900, 600));

        // Controls
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton startBtn = new JButton("Start");
        JButton stopBtn  = new JButton("Stop");

        MovementStrategy[] strategies = new MovementStrategy[] {
            new RandomWalkStrategy(),
            new SeekCenterStrategy(),
            new DriftRightStrategy()
        };
        JComboBox<MovementStrategy> strategyBox = new JComboBox<>(strategies);

        JButton addStaticObsBtn  = new JButton("Add Static Obstacle");
        JButton addMovingObsBtn  = new JButton("Add Moving Obstacle");
        JButton clearObsBtn      = new JButton("Clear Obstacles");

        controls.add(startBtn);
        controls.add(stopBtn);
        controls.add(new JLabel("Strategy:"));
        controls.add(strategyBox);
        controls.add(addStaticObsBtn);
        controls.add(addMovingObsBtn);
        controls.add(clearObsBtn);

        startBtn.addActionListener(e -> gamePanel.start());
        stopBtn.addActionListener(e -> gamePanel.stop());
        strategyBox.addActionListener(e -> {
            MovementStrategy selected = (MovementStrategy) strategyBox.getSelectedItem();
            if (selected != null) gamePanel.setMovementStrategy(selected);
        });
        addStaticObsBtn.addActionListener(e -> gamePanel.addRandomStaticObstacle());
        addMovingObsBtn.addActionListener(e -> gamePanel.addRandomMovingObstacle());
        clearObsBtn.addActionListener(e -> gamePanel.clearObstacles());

        setLayout(new BorderLayout());
        add(controls, BorderLayout.SOUTH);
        add(gamePanel, BorderLayout.CENTER);

        gamePanel.setMovementStrategy(strategies[0]);

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(RandomMotionGameModular::new);
    }
}

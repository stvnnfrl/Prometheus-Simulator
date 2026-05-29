package simulator.core;

import simulator.movement.*;
import simulator.ui.GamePanel;

import javax.swing.*;
import java.awt.*;

public class RandomMotionGameModular extends JFrame {
    private boolean placingStaticObstacle = false;
    private JTextField widthField;
    private JTextField heightField;


    public RandomMotionGameModular() {
        setTitle("Random Motion Game — Modular Movement + Dynamic Obstacles");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        GamePanel gamePanel = new GamePanel(this);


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

        // Add input fields for customizable obstacle size
        JPanel obstaclePanel = new JPanel();
        obstaclePanel.setLayout(new BoxLayout(obstaclePanel, BoxLayout.Y_AXIS));

        JPanel obstacleButtons = new JPanel((new FlowLayout(FlowLayout.LEFT)));
        obstacleButtons.add(addStaticObsBtn);
        obstacleButtons.add(addMovingObsBtn);
        obstacleButtons.add(clearObsBtn);

        JPanel obstacleInputs = new JPanel(new FlowLayout(FlowLayout.LEFT));
        widthField = new JTextField(4);
        heightField = new JTextField(4);

        obstacleInputs.add(new JLabel("Width (px, 40–150):"));
        obstacleInputs.add(widthField);
        widthField.setText("40");
        widthField.setBorder(BorderFactory.createEmptyBorder());

        obstacleInputs.add(new JLabel("Height (px, 40-150):"));
        obstacleInputs.add(heightField);
        heightField.setText("40");
        heightField.setBorder(BorderFactory.createEmptyBorder());

        obstaclePanel.add(obstacleButtons);
        obstaclePanel.add(obstacleInputs);

        controls.add(startBtn);
        controls.add(stopBtn);
        controls.add(new JLabel("Strategy:"));
        controls.add(strategyBox);
        controls.add(obstaclePanel);

        startBtn.addActionListener(e -> {
            gamePanel.start();

            addStaticObsBtn.setEnabled(false);
            addMovingObsBtn.setEnabled(false);
            clearObsBtn.setEnabled(false);
        });

        stopBtn.addActionListener(e -> {
            gamePanel.stop();

            addStaticObsBtn.setEnabled(true);
            addMovingObsBtn.setEnabled(true);
            clearObsBtn.setEnabled(true);
        });

        strategyBox.addActionListener(e -> {
            MovementStrategy selected = (MovementStrategy) strategyBox.getSelectedItem();
            if (selected != null) gamePanel.setMovementStrategy(selected);
        });

        addStaticObsBtn.addActionListener(e -> {
            placingStaticObstacle = true;
        });

        addMovingObsBtn.addActionListener(e -> gamePanel.addRandomMovingObstacle());
        clearObsBtn.addActionListener(e -> gamePanel.clearObstacles());


        gamePanel.setPreferredSize(new Dimension(900, 600));
        setLayout(new BorderLayout());
        add(controls, BorderLayout.SOUTH);
        add(gamePanel, BorderLayout.CENTER);

        gamePanel.setMovementStrategy(strategies[0]);

        pack();
        setResizable(false);
        setLocationRelativeTo(null);
        setVisible(true);
    }


    // <--------------- Helper methods to add customizable obstacles --------------->

    public boolean isPlacingStaticObstacle() {
        return placingStaticObstacle;
    }

    public JTextField getWidthField() { return widthField; }
    public JTextField getHeightField() { return heightField; }

    public void setPlacingStaticObstacle(boolean value) {
        placingStaticObstacle = value;
    }
    // <---------------------------------------------------------------------------->


    public static void main(String[] args) {
        SwingUtilities.invokeLater(RandomMotionGameModular::new);
    }
}

package simulator.core;

import simulator.movement.*;
import simulator.ui.GameModel;
import simulator.ui.GamePanel;

import javax.swing.*;
import java.awt.*;

public class RandomMotionGameModular extends JFrame {
    private JTextField obsWidthField;
    private JTextField obsHeightField;

    private final GameModel model;
    private final GamePanel gamePanel;

    public RandomMotionGameModular() {
        setTitle("Random Motion Game — Modular Movement + Dynamic Obstacles");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);


        model = new GameModel();

        // View get the model
        gamePanel = new GamePanel(model);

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
        obsWidthField = new JTextField(4);
        obsHeightField = new JTextField(4);

        obstacleInputs.add(new JLabel("Width (px, 40–150):"));
        obstacleInputs.add(obsWidthField);
        obsWidthField.setText("40");
        obsWidthField.setBorder(BorderFactory.createEmptyBorder());

        obstacleInputs.add(new JLabel("Height (px, 40-150):"));
        obstacleInputs.add(obsHeightField);
        obsHeightField.setText("40");
        obsHeightField.setBorder(BorderFactory.createEmptyBorder());

        obstaclePanel.add(obstacleButtons);
        obstaclePanel.add(obstacleInputs);

        controls.add(startBtn);
        controls.add(stopBtn);
        controls.add(new JLabel("Strategy:"));
        controls.add(strategyBox);
        controls.add(obstaclePanel);

        // **Could implement another class as a Controller for the events, but right now JFrame can
        // handle them.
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
            if (selected != null) model.setMovementStrategy(selected);
        });

        addStaticObsBtn.addActionListener(e -> {
            int w = Integer.parseInt(obsWidthField.getText());
            int h = Integer.parseInt(obsHeightField.getText());

            if (w < 40 || w > 150 ||
                h < 40 || h > 150) {
                JOptionPane.showMessageDialog(this,"Width and Height must be between 40 and 150 px");
                return;
            }

            gamePanel.startStaticPlacement(w, h);
        });

        addMovingObsBtn.addActionListener(e -> {
            model.addRandomMovingObstacle(gamePanel.getWidth(), gamePanel.getHeight());
            repaint();
        });


        clearObsBtn.addActionListener(e -> {
            model.clearObstacles();
            repaint();
        });


        // <--------------------- Frame setup ---------------------------->
        gamePanel.setPreferredSize(new Dimension(900, 600));
        setLayout(new BorderLayout());
        add(controls, BorderLayout.SOUTH);
        add(gamePanel, BorderLayout.CENTER);

        model.setMovementStrategy(strategies[0]);

        pack();
        model.initiate(gamePanel.getWidth(), gamePanel.getHeight());

        setResizable(false);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public JTextField getObsWidthField() { return obsWidthField; }
    public JTextField getObsHeightField() { return obsHeightField; }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(RandomMotionGameModular::new);
    }
}

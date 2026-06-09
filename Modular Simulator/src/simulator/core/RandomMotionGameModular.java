package simulator.core;

import simulator.movement.*;
import simulator.obstacles.Door;
import simulator.obstacles.FloorButton;
import simulator.ui.GameModel;
import simulator.ui.GamePanel;

import javax.swing.*;
import java.awt.*;

public class RandomMotionGameModular extends JFrame {
    private final JTextField obsWidthField;
    private final JTextField obsHeightField;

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
        JButton addDoorBtn       = new JButton("Add a Door");
        JButton clearObsBtn      = new JButton("Clear Obstacles");


        // <----------- Add description for Buttons --------->
        JButton addButtonBtn = new JButton("Add a Button");
        addButtonBtn.setAlignmentX(Component.CENTER_ALIGNMENT);

        ToolTipManager.sharedInstance().setInitialDelay(100); // ms before showing
        addButtonBtn.setToolTipText("Place a button for each door. Each door NEEDS a button to open it");

        JPanel obstaclePanel = new JPanel();
        obstaclePanel.setLayout(new BoxLayout(obstaclePanel, BoxLayout.Y_AXIS));

        JPanel obstacleButtons = new JPanel((new FlowLayout(FlowLayout.LEFT)));
        obstacleButtons.add(addStaticObsBtn);
        obstacleButtons.add(addDoorBtn);
        obstacleButtons.add(addButtonBtn);
        obstacleButtons.add(clearObsBtn);

        // <----------- Add input fields for customizable obstacle size --------->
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

        // <-------------------- Start and Stop ---------------------->
        startBtn.addActionListener(e -> {
            gamePanel.start();

            addStaticObsBtn.setEnabled(false);
            addDoorBtn.setEnabled(false);
            addButtonBtn.setEnabled(false);
            clearObsBtn.setEnabled(false);

            gamePanel.resetPlacement();
        });

        stopBtn.addActionListener(e -> {
            gamePanel.stop();

            addStaticObsBtn.setEnabled(true);
            addDoorBtn.setEnabled(model.getDoorCount() < 3);
            addButtonBtn.setEnabled(model.getButtonCount() < 3);
            clearObsBtn.setEnabled(true);
        });


        // <-------------------- Set movement ---------------------->
        strategyBox.addActionListener(e -> {
            MovementStrategy selected = (MovementStrategy) strategyBox.getSelectedItem();
            if (selected != null) model.setMovementStrategy(selected);
        });


        // <-------------------- Add Static blocks ---------------------->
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


        // <------------------ Adding doors instead of moving obs ---------------->
        gamePanel.setOnObstaclePlaced(obs -> {
            if (obs instanceof Door) {
                model.incrementDoorCount();
                if (model.getDoorCount() >= 3) {
                    addDoorBtn.setEnabled(false);
                }
            } else if (obs instanceof FloorButton) {
                model.incrementButtonCount();
                if (model.getButtonCount() >= 3) {
                    addButtonBtn.setEnabled(false);
                }
            }
        });

        addDoorBtn.addActionListener(e -> {
            gamePanel.startDoorPlacement();
        });


        // <---------------------- "Add buttons" button ------------------------->
        addButtonBtn.addActionListener(e -> {
            gamePanel.startButtonPlacement();
        });


        // <-------------------------- Clear button -------------------------->
        clearObsBtn.addActionListener(e -> {
            model.clearObstacles();
            gamePanel.resetPlacement();

            addDoorBtn.setEnabled(true);
            addButtonBtn.setEnabled(true);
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

    public static void main(String[] args) {
        SwingUtilities.invokeLater(RandomMotionGameModular::new);
    }
}

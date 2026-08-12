package simulator.core;

import simulator.debug.*;
import simulator.movement.*;
import simulator.movement.policy.PPOCratePolicy;
import simulator.obstacles.Door;
import simulator.obstacles.FloorButton;
import simulator.ui.GameModel;
import simulator.ui.GamePanel;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

public class RandomMotionGameModular extends JFrame {
    private final JTextField obsWidthField;
    private final JTextField obsHeightField;

    private final JLabel timerLabel;
    private Timer simulatorTimer;
    private int elapsedSeconds;

    private final GameModel model;
    private final GamePanel gamePanel;

    private boolean simulationHasStarted = false;

    private static final boolean SPATIAL_MEM_DEBUG_MODE = false;
    private SpatialMemoryViewer spatialMemoryViewer;

    private static final boolean PHEROMONE_GRID_DEBUG_MODE = true;
    private PheromoneGridViewer pheromoneGridViewer;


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

        timerLabel = new JLabel();
        timerLabel.setFont(new Font("Monospaced", Font.BOLD, 14));
        timerLabel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.GRAY, 1),
            BorderFactory.createEmptyBorder(2, 6, 2, 6)
        ));
        timerLabel.setMinimumSize(new Dimension(105, 25));
        timerLabel.setPreferredSize(new Dimension(120, 25));
        timerLabel.setMaximumSize(new Dimension(150, 25));
        timerLabel.setText("Timer: 0s");

        String[] strategyNames = {"Random Walk", "Seek Center", "Drift Right", "User Input",
            "Collect Leaf", "Collect Crate"
        };
        Supplier<MovementStrategy>[]  movementFactories = new Supplier[] {
            RandomWalkStrategy::new,
            SeekCenterStrategy::new,
            DriftRightStrategy::new,
            UserInputStrategy::new,
            HomeAndForageStrategy::new,
            () -> new CrateHelpStrategy(),
        };

        JComboBox<String> strategyBox = new JComboBox<>(strategyNames);
        strategyBox.setMaximumRowCount(4);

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
        JPanel obstacleInputs = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JPanel inputGrid = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 4, 2, 4);
        gbc.anchor = GridBagConstraints.WEST;

        obsWidthField = new JTextField(4);
        obsHeightField = new JTextField(4);
        obsWidthField.setText("40");
        obsHeightField.setText("40");

        gbc.gridx = 0; gbc.gridy = 0;
        inputGrid.add(new JLabel("Width (px, 40–150):"), gbc);
        gbc.gridx = 1;
        inputGrid.add(obsWidthField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        inputGrid.add(new JLabel("Height (px, 40–150):"), gbc);
        gbc.gridx = 1;
        inputGrid.add(obsHeightField, gbc);

        obstaclePanel.add(obstacleButtons);

        obstacleInputs.add(inputGrid);
        obstaclePanel.add(obstacleInputs);

        controls.add(startBtn);
        controls.add(stopBtn);
        controls.add(timerLabel);
        controls.add(new JLabel("Strategy:"));
        controls.add(strategyBox);
        controls.add(obstaclePanel);

        // <-------------------- Start and Stop ---------------------->
        startBtn.addActionListener(e -> {
            if (!simulationHasStarted) {
                model.spawnCollectibles();
                simulationHasStarted = true;
            }

            gamePanel.start();

            simulatorTimer.start();

            addStaticObsBtn.setEnabled(false);
            addDoorBtn.setEnabled(false);
            addButtonBtn.setEnabled(false);
            clearObsBtn.setEnabled(false);

            gamePanel.resetPlacement();
        });

        stopBtn.addActionListener(e -> {
            gamePanel.stop();
            simulatorTimer.stop();

            addStaticObsBtn.setEnabled(true);
            addDoorBtn.setEnabled(model.getDoorCount() < 3);
            addButtonBtn.setEnabled(model.getButtonCount() < 3);
            clearObsBtn.setEnabled(true);
        });

        // <-------------------- Timer ------------------------->
        elapsedSeconds = 0;
        simulatorTimer = new Timer(1000, e -> {
            elapsedSeconds++;
            timerLabel.setText("Timer: " + elapsedSeconds + "s");

            if (elapsedSeconds >= 180) { // originally 60
                elapsedSeconds = 0;
                timerLabel.setText("Timer: 0s");
                model.resetMap();

                if (SPATIAL_MEM_DEBUG_MODE) spatialMemoryViewer.rebuild(model.getAvatars());


                // at every reset, stop the simulation
                gamePanel.stop();
                simulatorTimer.stop();

                simulationHasStarted = false;

                addStaticObsBtn.setEnabled(true);
                addDoorBtn.setEnabled(model.getDoorCount() < 3);
                addButtonBtn.setEnabled(model.getButtonCount() < 3);
                clearObsBtn.setEnabled(true);

                // show new avatar positions after stopping
                gamePanel.repaint();
            }
        });

        gamePanel.setOnWin(() -> {
            elapsedSeconds = 0;
            timerLabel.setText("Timer: 0s");
            model.resetMap();

            if (SPATIAL_MEM_DEBUG_MODE) spatialMemoryViewer.rebuild(model.getAvatars());

            gamePanel.stop();
            simulatorTimer.stop();

            simulationHasStarted = false;

            addStaticObsBtn.setEnabled(true);
            addDoorBtn.setEnabled(model.getDoorCount() < 3);
            addButtonBtn.setEnabled(model.getButtonCount() < 3);
            clearObsBtn.setEnabled(true);

            gamePanel.repaint();
        });


        // <-------------------- Set movement ---------------------->
        strategyBox.addActionListener(e -> {
            int i = strategyBox.getSelectedIndex();
            if (i >= 0) model.setMovementStrategy(movementFactories[i]);
            gamePanel.requestFocusInWindow();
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


        // <------------ Adding doors instead of moving obs ----------->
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

        pack();
        model.initiate(gamePanel.getWidth(), gamePanel.getHeight());
        model.setMovementStrategy(RandomWalkStrategy::new);

        if (SPATIAL_MEM_DEBUG_MODE) {
            spatialMemoryViewer = new SpatialMemoryViewer(model.getAvatars(), model.getCanvasWidth(), model.getCanvasHeight());
            spatialMemoryViewer.setVisible(true);
            gamePanel.addDebugTickListener(spatialMemoryViewer::refresh);
        }

        if (PHEROMONE_GRID_DEBUG_MODE) {
            pheromoneGridViewer = new PheromoneGridViewer(model.getPheromoneGrid(), model.getObstacles(), model.getAvatars(),
                model.getCanvasWidth(), model.getCanvasHeight());
            pheromoneGridViewer.setVisible(true);
            gamePanel.addDebugTickListener(pheromoneGridViewer::refresh);
        }

        setResizable(false);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(RandomMotionGameModular::new);
    }
}

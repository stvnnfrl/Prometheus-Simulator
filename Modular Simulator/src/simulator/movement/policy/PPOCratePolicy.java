package simulator.movement.policy;

import ai.onnxruntime.*;
import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.memory.PathIntegrationMemory;
import simulator.sensors.mechanoreception.CrateSlots;
import simulator.sensors.mechanoreception.MechanoReading;

import java.nio.FloatBuffer;
import java.util.Map;

public class PPOCratePolicy implements CrateDecisionPolicy {
    private static final int LSTM_LAYERS = 1;
    private static final int LSTM_HIDDEN = 64;
    private static final int OBS_DIM = 25;
    private static final int ACTION_WAIT = 8;
    private static final int ACTION_RELEASE = 9;

    // One model shared accross all ants
    private static final OrtEnvironment ENV;
    private static final OrtSession SESSION;

    static {
        try {
            ENV = OrtEnvironment.getEnvironment();
            SESSION = ENV.createSession("PrometheusRL/models/crate_policy.onnx", new OrtSession.SessionOptions());
        } catch (OrtException e) {
            throw new RuntimeException("Failed to load crate_policy.onnx", e);
        }
    }

    // Each ant recurrent state
    private final float[] h = new float[LSTM_LAYERS * LSTM_HIDDEN];
    private final float[] c = new float[LSTM_LAYERS * LSTM_HIDDEN];


    private int decidedAtTick = -1;
    private int tickCounter = 0;
    private Integer decidedSide = null;
    private CrateAction decidedMode = CrateAction.MOVE;

    @Override
    public boolean shouldRelease(MechanoReading grip, PathIntegrationMemory path, Avatar self, int currentSlot) {
        tickCounter++;

        if (currentSlot != -1 && !grip.crateGripped()) {
            return false;
        }

        int action = runInference(grip, path, self);
        decidedAtTick = tickCounter;

        if (action == ACTION_RELEASE) {
            decidedSide = null;
            return true;
        }
        if (action == ACTION_WAIT) {
            decidedSide = null;
            decidedMode = CrateAction.MOVE;
            return false;
        }

        int newSide = action / 2;
        CrateAction newMode = (action % 2 == 0) ? CrateAction.PUSH : CrateAction.PULL;
        int currentSide = (currentSlot == -1) ? -1 : currentSlot / 2;

        if (currentSide != -1 && newSide != currentSide) {
            // wants a different side while already holding a valid one:
            // release first which matches the training env's constraint
            decidedSide = null;
            return true;
        }

        decidedSide = newSide;
        decidedMode = newMode;
        return false;
    }

    @Override
    public int chooseSlot(MechanoReading grip, Avatar self) {
        if (decidedAtTick != tickCounter || decidedSide == null) {
            return -1;
        }
        int sideBase = decidedSide * 2;
        if (!grip.isSlotOccupied(sideBase)) return sideBase;
        if (!grip.isSlotOccupied(sideBase + 1)) return sideBase + 1;
        return -1;
    }

    @Override
    public CrateAction chooseAction(MechanoReading grip, PathIntegrationMemory path, Avatar self, CrateSlots.SlotPose pose) {
        if (decidedAtTick != tickCounter) {
            return CrateAction.MOVE;
        }
        return decidedMode;
    }

    // <------------------------- Inference ------------------------------->
    private int runInference(MechanoReading grip, PathIntegrationMemory path, Avatar self) {
        float[] observations = buildObservation(grip, path, self);

        try (
            OnnxTensor observationTensor = OnnxTensor.createTensor(ENV, FloatBuffer.wrap(observations), new long[]{1, OBS_DIM});
            OnnxTensor hTensor = OnnxTensor.createTensor(ENV, FloatBuffer.wrap(h), new long[]{LSTM_LAYERS, 1, LSTM_HIDDEN});
            OnnxTensor cTensor = OnnxTensor.createTensor(ENV, FloatBuffer.wrap(c), new long[]{LSTM_LAYERS, 1, LSTM_HIDDEN})
        ) {
            Map<String, OnnxTensor> inputs = Map.of("obs", observationTensor, "h_in", hTensor, "c_in", cTensor);

            try (OrtSession.Result result = SESSION.run(inputs)) {
                long[] actionOut = (long[]) result.get("action").get().getValue();
                float[][][] hOut = (float[][][]) result.get("h_out").get().getValue();
                float[][][] cOut = (float[][][]) result.get("c_out").get().getValue();

                flatten(hOut, h);
                flatten(cOut, c);

                return (int) actionOut[0];
            }
        } catch (OrtException e) {
            throw new RuntimeException("ONNX inference failed", e);
        }
    }

    private void flatten(float[][][] source, float[] destination) {
        int idx = 0;
        for (float[][] layer : source)
            for (float[] batch : layer)
                for (float v : batch)
                    destination[idx++] = v;
    }


    /** Must match rl_env/crate_help_env.py's _observe() field-for-field, in the exact same order. */
    private float[] buildObservation(MechanoReading grip, PathIntegrationMemory path, Avatar self) {
        float[] observations = new float[OBS_DIM];
        // TODO: occupancy[4], home-alignment[4], side_onehot[5], mode_onehot[3],
        // dist[1] -- all computable now from grip/path/self, same math as
        // HeuristicCratePolicy + crate_help_env.py's _observe().
        // push_blocked[4], pull_blocked[4] -- placeholder zeros until the
        // Mandibles extension from the BLOCK_LOOKAHEAD answer exists. Real
        // sensor data has to replace this before obstacle behavior is
        // trustworthy; zeros here just means "never appears blocked."
        return observations;
    }
}

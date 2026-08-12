package simulator.movement.policy;

import ai.onnxruntime.*;
import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.memory.CrateResistanceMemory;
import simulator.memory.PathIntegrationMemory;
import simulator.sensors.mechanoreception.CrateSlots;
import simulator.sensors.mechanoreception.MechanoReading;

import java.nio.FloatBuffer;
import java.util.Map;

public class PPOCratePolicy implements CrateDecisionPolicy {
    private static final int LSTM_LAYERS = 1;
    private static final int LSTM_HIDDEN = 64;
    private static final int OBSERVATION_DIM = 18;
    private static final int ACTION_WAIT = 8;
    private static final int ACTION_RELEASE = 9;
    private static final float CRATE_DIST_SCALE = 400.0f;
    private static final float RESISTANCE_SCALE = 0.3f;

    // One model shared accross all ants
    private static final OrtEnvironment ENV;
    private static final OrtSession SESSION;

    static {
        try {
            ENV = OrtEnvironment.getEnvironment();
            SESSION = ENV.createSession(
                "Prometheus RL/models/crate_help_policy.onnx",
                new OrtSession.SessionOptions()
            );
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
    public boolean shouldRelease(MechanoReading grip, PathIntegrationMemory path, CrateResistanceMemory resistance, Avatar self, int currentSlot) {
        tickCounter++;

        if (currentSlot != -1 && !grip.crateGripped()) {
            return false;
        }

        int action = runInference(grip, path, resistance, self, currentSlot);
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
    private int runInference(MechanoReading grip, PathIntegrationMemory path, CrateResistanceMemory resistance,
                             Avatar self, int currentSlot) {
        float[] observations = buildObservation(grip, path, resistance, self, currentSlot);

        try (
            OnnxTensor observationTensor = OnnxTensor.createTensor(ENV, FloatBuffer.wrap(observations), new long[]{1, OBSERVATION_DIM});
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
    private float[] buildObservation(MechanoReading grip, PathIntegrationMemory path, CrateResistanceMemory resistance,
                                     Avatar self, int currentSlot) {
        float[] observations = new float[OBSERVATION_DIM];
        int i = 0;

        // occupancy[4]
        for (int s = 0; s < 4; s++) {
            int count = 0;
            if (grip.isSlotOccupied(s * 2)) count++;
            if (grip.isSlotOccupied(s * 2 + 1)) count++;
            observations[i++] = count / 2.0f;
        }

        // alignments[4]
        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();

        double crateToHomeX = path.getVectorHomeX() + (selfCx - grip.crateCenterX());
        double crateToHomeY = path.getVectorHomeY() + (selfCy - grip.crateCenterY());
        double crateHomeLen = Math.hypot(crateToHomeX, crateToHomeY);
        double homeDirX = crateHomeLen > 1e-6 ? crateToHomeX / crateHomeLen : 0.0;
        double homeDirY = crateHomeLen > 1e-6 ? crateToHomeY / crateHomeLen : 0.0;

        for (int s = 0; s < 4; s++) {
            CrateSlots.SlotPose pose = CrateSlots.worldPose(grip.crateCenterX(), grip.crateCenterY(), grip.crateAngle(), s * 2);
            observations[i++] = (float) (pose.normalX() * homeDirX + pose.normalY() * homeDirY);
        }

        // side_onehot[5]
        int currentSide = (currentSlot == -1) ? 4 : currentSlot / 2;
        for (int s = 0; s < 5; s++) {
            observations[i++] = (s == currentSide) ? 1f : 0f;
        }

        // mode_onehot[3] -- PUSH=0, PULL=1, WAIT/MOVE=2 (same order as crate_help.env.py)
        int modeIndex = (decidedMode == CrateAction.PUSH) ? 0 : (decidedMode == CrateAction.PULL) ? 1 : 2;
        for (int m = 0; m < 3; m++) {
            observations[i++] = (m == modeIndex) ? 1f : 0f;
        }

        // dist[1]
        observations[i++] = (float) Math.max(0.0, Math.min(1.0, crateHomeLen / CRATE_DIST_SCALE));

        // resistance[1]
        double resistanceEma = (resistance != null) ? resistance.getDisplacementEma() : 0.0;
        observations[i] = (float) Math.max(0.0, Math.min(1.0, resistanceEma / RESISTANCE_SCALE));

        return observations;
    }
}

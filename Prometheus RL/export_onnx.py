from torch import nn
import torch
from sb3_contrib import RecurrentPPO

class ExportableCrateHelpPolicy(nn.Module):
    def __init__(self, policy):
        super().__init__()
        self.policy = policy
        self.zero_start = torch.zeros((1,), dtype=torch.float32)

    def forward(self, observations, h_in, c_in):
        distribution, (h_out, c_out) = self.policy.get_distribution(observations, (h_in, c_in), self.zero_start)
        action = distribution.mode()
        return action, h_out, c_out


def main():
    model = RecurrentPPO.load("models/crate_help_policy_lstm")
    policy = model.policy
    policy.eval()

    n_layers = policy.lstm_actor.num_layers
    hidden = policy.lstm_actor.hidden_size
    observations_dim = policy.observation_space.shape[0]

    wrapper = ExportableCrateHelpPolicy(policy)
    wrapper.eval()

    dummy_observations = torch.zeros((1, observations_dim), dtype=torch.float32)
    dummy_h = torch.zeros((n_layers, 1, hidden), dtype=torch.float32)
    dummy_c = torch.zeros((n_layers, 1, hidden), dtype=torch.float32)

    torch.onnx.export(
        wrapper, (dummy_observations, dummy_h, dummy_c), "models/crate_help_policy.onnx",
        input_names=["obs", "h_in", "c_in"],
        output_names=["action", "h_out", "c_out"],
        opset_version=17,
        dynamo=False,  # legacy exported used because the dynamo path needs onnxscript and isn't needed here
    )
    print(f"exported. LSTM: {n_layers} layer(s), hidden={hidden}, obs_dim={observations_dim}")

if __name__ == "__main__":
    main()
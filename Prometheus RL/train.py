from sb3_contrib import RecurrentPPO
from rl_env.crate_help_vec_env import CrateHelpVecEnv


def main():
    env = CrateHelpVecEnv(n_scenes=8, num_agents=4)

    model = RecurrentPPO(
        "MlpLstmPolicy",
        env,
        n_steps=256, 
        batch_size=256,
        n_epochs=10,
        learning_rate=3e-4,
        gamma=0.99,
        gae_lambda=0.95,
        ent_coef=0.01,
        policy_kwargs=dict(lstm_hidden_size=64, n_lstm_layers=1),
        verbose=1,
        tensorboard_log="./tb_logs",
    )

    model.learn(total_timesteps=930_000) 
    model.save("models/crate_help_policy_lstm")


if __name__ == "__main__":
    main()
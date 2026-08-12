"""
Vectorized wrapper for the Crate-help reinforcement learning environment.

This SB3 VecEnv manages multiple independent CrateEnv scenes and presents
their agents as a single batch of environments to PPO/RecurrentPPO.

Each scene contains a fixed number of ants sharing the same policy. The
wrapper:
    - Runs each CrateEnv scene independently.
    - Combines observations, rewards, and termination signals into one batch.
    - Maps SB3's flat action array back to each scene's individual agents.
    - Automatically resets a scene when all of its agents terminate.
    - Preserves terminal observations for SB3 when a scene is reset.

This provides vectorized training without requiring SuperSuit and allows
multiple independent crate scenarios to generate training data each step.
"""

import numpy as np
from stable_baselines3.common.vec_env import VecEnv
from rl_env.crate_help_env import CrateHelpEnv


class CrateHelpVecEnv(VecEnv):
    def __init__(self, n_scenes=8, num_agents=4, **env_kwargs):
        self.envs = [CrateHelpEnv(num_agents=num_agents, seed=i, **env_kwargs) for i in range(n_scenes)]
        self.num_agents = num_agents
        self.agent_names = self.envs[0].possible_agents

        observation_space = self.envs[0].observation_space(self.agent_names[0])
        action_space = self.envs[0].action_space(self.agent_names[0])
        super().__init__(n_scenes * num_agents, observation_space, action_space)

        for env in self.envs:
            env.reset()
        self._actions = None

    def reset(self):
        batches = []
        for env in self.envs:
            self.observations, _ = env.reset()
            batches.append(self._stack(self.observations))
        return np.concatenate(batches, axis=0)

    def step_async(self, actions):
        self._actions = actions

    def step_wait(self):
        observations_all, rewards_all, done_all, info_all = [], [], [], []

        for i, env in enumerate(self.envs):
            base = i * self.num_agents

            """
            scene_actions = {
                "ant_0": 3,
                "ant_1": 6,
                "ant_2": 1,
                "ant_3": 8
            }
            """
            scene_actions = {name: int(self._actions[base + j]) for j, name in enumerate(self.agent_names)}
            observations, rewards, terms, truncs, infos = env.step(scene_actions)
            dones = {a: terms[a] or truncs[a] for a in self.agent_names}

            observations_arr = self._stack(observations)
            rewards_arr = np.array([rewards[a] for a in self.agent_names], dtype=np.float32)
            done_array = np.array([dones[a] for a in self.agent_names], dtype=bool)
            info_list = [dict(infos[a]) for a in self.agent_names]

            if not env.agents:
                for j in range(self.num_agents):
                    info_list[j]["terminal_observation"] = observations_arr[j].copy()
                reset_observation, _ = env.reset()
                observations_arr = self._stack(reset_observation)

            observations_all.append(observations_arr)
            rewards_all.append(rewards_arr)
            done_all.append(done_array)
            info_all.extend(info_list)


        return (
            np.concatenate(observations_all, axis=0),
            np.concatenate(rewards_all, axis=0),
            np.concatenate(done_all, axis=0),
            info_all
        )


    def _stack(self, observation_dict):
        return np.stack([observation_dict[a] for a in self.agent_names])

    def close(self):
        pass

    def get_attr(self, attr_name, indices=None):
        return [None] * self.num_envs

    def set_attr(self, attr_name, value, indices=None):
        pass

    def env_method(self, method_name, *args, indices=None, **kwargs):
        return [None] * self.num_envs

    def env_is_wrapped(self, wrapper_class, indices=None):
        return [False] * self.num_envs

    def seed(self, seed=None):
        return [seed] * self.num_envs

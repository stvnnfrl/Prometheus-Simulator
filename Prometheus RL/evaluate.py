import numpy as np
from sb3_contrib import RecurrentPPO
from rl_env.crate_help_env import CrateHelpEnv, PUSH, PULL, WAIT, ACTION_RELEASE, ACTION_WAIT

def heuristic_action(env, agent):
    current_slot = env.agent_slot[agent]
    # Not attached to a Crate
    if current_slot == -1:
        best_side, best_dist = None, float("inf")
        for s in range(4):
            if env._side_occupancy(s) >= 2:
                continue
            _, normal = env._world_slot_pose(s * 2)
            d = abs(np.dot(normal, env._home_dir(env.crate_pos)))
            if d < best_dist:
                best_dist, best_side = d, s

        if best_side is None:
            return ACTION_WAIT

        _, normal = env._world_slot_pose(best_side * 2)
        alignment = np.dot(normal, env._home_dir(env.crate_pos))
        return best_side * 2 + (PULL if alignment > 0 else PUSH)

    # Already attached to a Crate
    side = current_slot // 2
    _, normal = env._world_slot_pose(side * 2)
    alignment = np.dot(normal, env._home_dir(env.crate_pos))
    if abs(alignment) < 0.15:
        return ACTION_WAIT
    return side * 2 + (PULL if alignment > 0 else PUSH)

def run_episodes(policy_fn, n_episodes=50, num_agents=4, seed_offset=0):
    env = CrateHelpEnv(num_agents=num_agents)
    successes, ticks_used, total_reward = 0, [], []

    for ep in range(n_episodes):
        observations, _ = env.reset(seed=seed_offset + ep)
        lstm_state = None
        episode_start = np.ones((num_agents,), dtype=bool)
        ep_reward = 0.0

        while env.agents:
            actions = policy_fn(env, observations, lstm_state, episode_start)
            if isinstance(actions, tuple):
                actions, lstm_state = actions

            episode_start = np.zeros((num_agents,), dtype=bool)
            observations, rewards, _, _, _= env.step(actions)
            ep_reward += sum(rewards.values())

        successes += 1 if env.tick < env.max_ticks else 0
        ticks_used.append(env.tick)
        total_reward.append(ep_reward)

    return {"success_rate": successes / n_episodes, "avg_ticks": np.mean(ticks_used), "avg_reward": np.mean(total_reward)}


def heuristic_policy_fn(env, observations, lstm_state, episode_start):
    return {a: heuristic_action(env, a) for a in env.agents}


def make_rl_policy_fn(model):
    def rl_policy_fn(env, observations, lstm_state, episode_start):
        obs_batch = np.stack([observations[a] for a in env.agents])
        actions, lstm_state = model.predict(obs_batch, state=lstm_state, episode_start=episode_start, deterministic=True)
        return {a: int(actions[i]) for i, a in enumerate(env.agents)}, lstm_state
    return rl_policy_fn


if __name__ == "__main__":
    model = RecurrentPPO.load("models/crate_help_policy_lstm")
    print("heuristic:", run_episodes(heuristic_policy_fn, n_episodes=50))
    print("rl:", run_episodes(make_rl_policy_fn(model), n_episodes=50))
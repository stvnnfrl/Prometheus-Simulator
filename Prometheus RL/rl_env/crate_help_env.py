"""
Crate-help reinforcement learning environment.

This PettingZoo ParallelEnv trains the decision layer of CrateHelpStrategy.
The environment begins after an ant has already reached a crate and attached
to a working slot. RL is responsible only for choosing:
    - which crate side to assist from
    - whether to push, pull, or hold

The environment approximates the physics and constraints of Crate.java and
AntAgent.java while simplifying non-essential details:
    - No approach/orbit navigation cost; side selection is immediate.
    - No obstacle, wall, or collision handling.
    - Slot occupancy is modeled per crate face (capacity 2); A/B slots share 
      the same face direction but have distinct positions.
    - Obstacles are axis-aligned rectangles only (matches StaticRectObstacle);
      no doors, no other avatars physically present.

This separation allows the learned policy to replace only the strategic
crate-help decisions while preserving the existing swarm simulation.
"""

import numpy as np
from gymnasium import spaces
from pettingzoo import ParallelEnv

CRATE_SIZE = 80.0
CRATE_HALF = CRATE_SIZE / 2.0
CRATE_DIAG = CRATE_HALF * np.sqrt(2)
CRATE_MASS = 4.0

CRATE_INERTIA = (1.0 / 6.0) * CRATE_MASS * CRATE_SIZE ** 2
TORQUE_SCALE = 0.2

ANT_MASS = 1.0
MASS_SHARE = ANT_MASS / (ANT_MASS + CRATE_MASS)

TANGENT_OFFSET = 20.0 # matches CrateSlots.TANGENT_OFFSENT
SIDE_NAMES = ["TOP", "BOTTOM", "LEFT", "RIGHT"]

PUSH, PULL, WAIT = 0, 1, 2 # CrateAction types
N_ACTIONS = len(SIDE_NAMES) * 2 + 2 
ACTION_WAIT = N_ACTIONS - 2
ACTION_RELEASE = N_ACTIONS - 1

WORLD_W, WORLD_H = 900.0, 600.0
HOME_POS = np.array([WORLD_W / 2.0, WORLD_H / 2.0])
MAX_TICKS_PER_EPISODE = 1200
ARRIVAL_DIST = 33.0 # radial distance: sqrt(24 ** 2 + 24 ** 2)
SPAWN_DIST_RANGE = (150.0, 280.0)
CRATE_DIST_SCALE = 400.0

PROGRESS_SCALE = 1.0
STEP_COST = -0.01
INVALID_SLOT_PENALTY = -0.05
TERMINAL_BONUS = 5.0

# For obstacles
N_OBSTACLES_RANGE = (0, 2)   # inclusive, randomized per episode
OBSTACLE_SIZE_RANGE = (60.0, 160.0)
OBSTACLE_CLEARANCE = 80.0    # keep obstacles from spawning on top of home/crate start
BLOCK_LOOKAHEAD = 30.0

# Copy of CrateSlots.getLocalFrame: slot 0..7 = TOP-A/B, BOTTOM-A/B, LEFT-A/B, RIGHT-A/B.
def _local_frame(slot):
    tangent = TANGENT_OFFSET if slot % 2 == 1 else -TANGENT_OFFSET
    side = slot // 2

    if side == 0:
        return np.array([tangent, -CRATE_HALF]), np.array([0.0, -1.0])
    if side == 1:
        return np.array([tangent, CRATE_HALF]), np.array([0.0, 1.0])
    if side == 2:
        return np.array([-CRATE_HALF, tangent]), np.array([-1.0, 0.0])
    if side == 3:
        return np.array([CRATE_HALF, tangent]), np.array([1.0, 0.0])

def _rect_corners(rect):
    x, y, w, h = rect
    return np.array([[x,y], [x + w, y], [x + w, y + h], [x, y + h]])

def _project(corners, axis):
    proj = corners @ axis
    return proj.min(), proj.max()

# Copy of Crate.satResolve: 4-axis SAT between the rotate crate and an axis aligned rectangle.
def _sat_resolve(crate_pos, crate_angle, rect):
    cos, sin = np.cos(crate_angle), np.sin(crate_angle)
    local = np.array([[-CRATE_HALF, -CRATE_HALF], [CRATE_HALF, -CRATE_HALF],
                       [CRATE_HALF, CRATE_HALF], [-CRATE_HALF, CRATE_HALF]])
    crate_corners = np.array([
        [lx * cos - ly * sin + crate_pos[0], lx * sin + ly * cos + crate_pos[1]] for lx, ly in local
    ])

    obs_corners = _rect_corners(rect)

    axes = [np.array([cos, sin]), np.array([-sin, cos]), np.array([1.0, 0.0]), np.array([0.0, 1.0])]
    min_overlap = float("inf")
    mtv = np.zeros(2)

    for axis in axes:
        a_min, a_max = _project(crate_corners, axis)
        b_min, b_max = _project(obs_corners, axis)

        if a_max < b_min or b_max < a_min:
            return None

        overlap = min(a_max, b_max) - max(a_min, b_min)
        if overlap < min_overlap:
            min_overlap = overlap
            crate_center_proj = crate_pos @ axis
            obs_center_proj = (b_min + b_max) / 2.0
            direction = -1.0 if crate_center_proj < obs_center_proj else 1.0
            mtv = axis * overlap * direction

    return mtv
            

class CrateHelpEnv(ParallelEnv):
    metadata = {"name": "crate_env_v1"}

    def __init__(self, num_agents=4, max_ticks=MAX_TICKS_PER_EPISODE, seed=None):
        self.possible_agents = [f"ant_{i}" for i in range(num_agents)]
        self.agents = []
        self.max_ticks = max_ticks
        self._rng = np.random.default_rng(seed)

    def observation_space(self, agent):
        return spaces.Box(
            low=-1.0,
            high=1.0, 
            shape=(25,), 
            dtype=np.float32
        )

    def action_space(self, agent):
        return spaces.Discrete(N_ACTIONS)

    def reset(self, seed=None, options=None):
        if seed is not None:
            self._rng = np.random.default_rng(seed)

        self.agents = list(self.possible_agents)
        self.tick = 0

        angle0 = self._rng.uniform(0, 2 * np.pi)
        dist0 = self._rng.uniform(*SPAWN_DIST_RANGE)
        self.crate_pos = HOME_POS + dist0 * np.array([np.cos(angle0), np.sin(angle0)])
        self.crate_pos[0] = np.clip(self.crate_pos[0], CRATE_DIAG, WORLD_W - CRATE_DIAG)
        self.crate_pos[1] = np.clip(self.crate_pos[1], CRATE_DIAG, WORLD_H - CRATE_DIAG)
        self.crate_angle = self._rng.uniform(0, 2 * np.pi)

        self.obstacles = self._spawn_obstacles()

        self.agent_slot = {a: -1 for a in self.agents}
        self.agent_mode = {a: WAIT for a in self.agents}
        self.retreat_carry = {a: np.zeros(2) for a in self.agents}

        observations = {a: self._observe(a) for a in self.agents}
        infos = {a:{} for a in self.agents}
        return observations, infos

    def step(self, actions):
        self.tick += 1
        rewards = {a: STEP_COST for a in self.agents}
        infos = {a: {} for a in self.agents}

        # The agent chooses where to stand and what to do
        for agent in self.agents:
            # Wait and release cases
            action = actions[agent]
            if action == ACTION_RELEASE:
                self.agent_slot[agent] = -1
                self.agent_mode[agent] = WAIT
                continue
            if action == ACTION_WAIT:
                self.agent_mode[agent] = WAIT
                continue

            # Push and pull cases on a side
            side, mode = divmod(action, 2)
            current_slot = self.agent_slot[agent]
            current_side = current_slot // 2 if current_slot != -1 else -1

            if current_slot == -1:
                new_slot = self._assign_slot(side)
                if new_slot == -1:
                    rewards[agent] += INVALID_SLOT_PENALTY
                else:
                    self.agent_slot[agent] = new_slot
                    self.retreat_carry[agent][:] = 0.0
                    self.agent_mode[agent] = mode
            elif side == current_side:
                self.agent_mode[agent] = mode
            else:
                self.agent_slot[agent] = -1
                self.agent_mode[agent] = WAIT

        
        # Sequential, one agent at a time applies its action
        for agent in self.agents:
            slot = self.agent_slot[agent]
            mode = self.agent_mode[agent]
            if slot == -1 or mode == WAIT:
                continue

            before = self.crate_pos.copy()
            home_dir_before = self._home_dir(before)

            if mode == PUSH:
                self._apply_push(slot)
            elif mode == PULL:
                self._apply_pull(agent, slot)

            displacement = self.crate_pos - before
            rewards[agent] += PROGRESS_SCALE * float(np.dot(displacement, home_dir_before))

        self._resolve_obstacle_collisions()

        # Check if the episode is finished and return results
        dist_to_home = float(np.linalg.norm(self.crate_pos - HOME_POS))
        done = dist_to_home < ARRIVAL_DIST
        truncated = self.tick >= self.max_ticks

        if done:
            active = [a for a in self.agents if self.agent_slot[a] != -1] or self.agents # Handle division by 0, though it may never be necessary
            for a in active:
                rewards[a] += TERMINAL_BONUS / len(active)

        terminations = {a: done for a in self.agents}
        truncations = {a: truncated for a in self.agents}
        observations = {a: self._observe(a) for a in self.agents}

        if done or truncated:
            self.agents = []
        return observations, rewards, terminations, truncations, infos


# <------------------------- Obstacles ---------------------------------->
    def _spawn_obstacles(self):
        n = int(self._rng.integers(N_OBSTACLES_RANGE[0], N_OBSTACLES_RANGE[1] + 1))
        obstacles = []
        attempts = 0
        while len(obstacles) < n and attempts < 50:
            attempts += 1
            w = self._rng.uniform(*OBSTACLE_SIZE_RANGE)
            h = self._rng.uniform(*OBSTACLE_SIZE_RANGE)
            x = self._rng.uniform(0, WORLD_W - w)
            y = self._rng.uniform(0, WORLD_H - h)
            rect = (x, y, w, h)
            if self._too_close(rect, HOME_POS) or self._too_close(rect, self.crate_pos):
                continue
            obstacles.append(rect)
        return obstacles

    def _too_close(self, rect, point):
        x, y, w, h = rect
        center = np.array([x + w / 2.0, y + h / 2.0])
        return np.linalg.norm(center - point) < (np.hypot(w, h) / 2.0 + OBSTACLE_CLEARANCE)

    def _resolve_obstacle_collisions(self):
        self.crate_pos[0] = np.clip(self.crate_pos[0], CRATE_DIAG, WORLD_W - CRATE_DIAG)
        self.crate_pos[1] = np.clip(self.crate_pos[1], CRATE_DIAG, WORLD_H - CRATE_DIAG)
        for rect in self.obstacles:
            mtv = _sat_resolve(self.crate_pos, self.crate_angle, rect)
            if mtv is not None:
                self.crate_pos = self.crate_pos + mtv

    def _position_blocked(self, test_pos):
        if test_pos[0] < CRATE_DIAG or test_pos[0] > WORLD_W - CRATE_DIAG:
            return True
        if test_pos[1] < CRATE_DIAG or test_pos[1] > WORLD_H - CRATE_DIAG:
            return True
        for rect in self.obstacles:
            if _sat_resolve(test_pos, self.crate_angle, rect) is not None:
                return True
        return False

    def _direction_blocked(self, side, sign):
        _, normal = self._world_slot_pose(side * 2)
        test_pos = self.crate_pos + sign * normal * BLOCK_LOOKAHEAD
        return self._position_blocked(test_pos)


# <------------------------- Physics helpers ----------------------------->
    def _world_slot_pose(self, slot):
        local_pos, local_normal = _local_frame(slot)
        cos, sin = np.cos(self.crate_angle), np.sin(self.crate_angle)

        world_pos = np.array([
            local_pos[0] * cos - local_pos[1] * sin,
            local_pos[0] * sin + local_pos[1] * cos
        ]) + self.crate_pos

        world_normal = np.array([
            local_normal[0] * cos - local_normal[1] * sin,
            local_normal[0] * sin + local_normal[1] * cos
        ])

        return world_pos, world_normal

    def _apply_force(self, dx, dy, contact):
        if dx == 0 and dy == 0:
            return

        rx, ry = contact - self.crate_pos
        self.crate_pos = self.crate_pos + np.array([dx, dy])
        torque = rx * dy - ry * dx
        self.crate_angle += (torque / CRATE_INERTIA) * TORQUE_SCALE

        self._resolve_obstacle_collisions()

    def _apply_push(self, slot):
        contact, normal = self._world_slot_pose(slot)
        force_dir = -normal
        if abs(force_dir[0]) > 1e-9:
            self._apply_force(np.sign(force_dir[0]) * MASS_SHARE, 0, contact)
        if abs(force_dir[1]) > 1e-9:
            self._apply_force(0, np.sign(force_dir[1]) * MASS_SHARE, contact)

    def _apply_pull(self, agent, slot):
        contact, normal = self._world_slot_pose(slot)
        carry = self.retreat_carry[agent]
        for axis in (0, 1):
            if abs(normal[axis]) <= 1e-9:
                continue

            carry[axis] += MASS_SHARE
            if carry[axis] >= 1.0:
                carry[axis] -= 1.0
                step = [0.0, 0.0]
                step[axis] = float(np.sign(normal[axis]))
                self._apply_force(step[0], step[1], contact)

    def _slot_taken(self, slot):
        return any(self.agent_slot[a] == slot for a in self.agents)

    def _assign_slot(self, side):
        for slot in (side * 2, side * 2 + 1): # A, then B
            if not self._slot_taken(slot):
                return slot
        return -1

    def _side_occupancy(self, side):
        return sum(1 for a in self.agents if self.agent_slot[a] // 2 == side)

    def _home_dir(self, from_pos):
        v = HOME_POS - from_pos
        n = np.linalg.norm(v)
        return v / n if n > 1e-6 else np.zeros(2)


# <------------------------- Observation ---------------------------------->
    def _observe(self, agent):
        occupancies = np.array([self._side_occupancy(s) for s in range(4)], dtype=np.float32) / 2.0

        home_dir = self._home_dir(self.crate_pos)
        alignments, push_blocked, pull_blocked = [], [], []
        for s in range(4):
            _, normal = self._world_slot_pose(s * 2)
            alignments.append(np.dot(normal, home_dir))
            push_blocked.append(1.0 if self._direction_blocked(s, -1.0) else 0.0)
            pull_blocked.append(1.0 if self._direction_blocked(s, 1.0) else 0.0)

        """
        For neural network:
        TOP     → [1,0,0,0,0]
        BOTTOM  → [0,1,0,0,0]
        LEFT    → [0,0,1,0,0]
        RIGHT   → [0,0,0,1,0]
        NONE    → [0,0,0,0,1]
        """
        current_slot = self.agent_slot[agent]
        current_side = current_slot // 2 if current_slot != -1 else 4
        side_onehot = np.zeros(5, dtype=np.float32)
        side_onehot[current_side] = 1.0

        mode_onehot = np.zeros(3, dtype=np.float32)
        mode_onehot[self.agent_mode[agent]] = 1.0

        dist = np.array([np.clip(np.linalg.norm(self.crate_pos - HOME_POS) / CRATE_DIST_SCALE, 0.0, 1.0)], dtype=np.float32)

        """
        np.concatenate([
            occupancies,   # 4 numbers: normalized number of ants on each side
            alignments,    # 4 numbers: how well each side's pushing/pulling direction points toward home
            side_onehot,   # 5 numbers: current side
            mode_onehot,   # 3 numbers: current mode
            dist           # 1 number: clipped "crate-home" distance 
            push_blocked   # 4 numbers: 1.0 if pushing is blocked (for each side), 0.0 otherwise
            pull_blocked   # 4 numbers: 1.0 if pulling is blocked (for each side), 0.0 otherwise
        ])
        """
        return np.concatenate([
            occupancies,
             np.array(alignments, dtype=np.float32),
            side_onehot, 
            mode_onehot, 
            dist,
            np.array(push_blocked, dtype=np.float32),
            np.array(pull_blocked, dtype=np.float32)
        ]).astype(np.float32)
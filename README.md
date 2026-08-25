# Prometheus Simulator
A Java Swing multiagent simulation of ant-colony-style collective behavior — biologically inspired sensors, stigmergic pheromone trails, 
path integration, and cooperative multi-agent crate transport. A companion reinforcement-learning pipeline trains a recurrent PPO
policy that can be swapped in for the simple crate-cooperation heuristic at runtime.

This README covers the Java simulator itself. For the RL training pipeline — the PettingZoo environment, PPO math, 
and the observation/action space the ONNX model was trained on — see Prometheus RL/README.md.

## Running it

1. Open Modular Simulator/ in IntelliJ and mark src as the sources root.  
2. Add onnxruntime-1.26.0.jar to the module's classpath (Project Structure → Libraries) — needed because
PPOCratePolicy loads a session in a static initializer.  
3. Run simulator.core.RandomMotionGameModular.main.  


## Overview

Each GameModel tick does these things in order:
1. Update the pheromone grid.  
2. Update all Obstacles and Collectibles.
3. Update each avatar
   - sense the environment (SensorManager.scan())
   - decide its next step (MovementStrategy.computeDelta())
   - move with Crate push/pull physics
   - remember (MemoryManager.update(dx, dy))

Memory is always updated from the realized, post-collision displacement rather than the intended move — a wall or
a stuck crate changes what an avatar actually believes happened.

A run ends when Home has collected everything (all batteries, a fully-consumed leaf, and the crate) or after 180 seconds,
whichever comes first — either way, the map resets and avatars re-scatter.

Default scene: 4 AntAgents, one Home, two static obstacles, 4 batteries, 1 leaf, and 1 crate (look in GameModel).

## Features
### Agents (`simulator.avatars`)

Both AntAgent and RobotAgent follow the same Avatar interface, so code for strategies and sensors can generally work with
either type without needing to know whether it's an ant or robot.

| Aspect | `AntAgent` (default) | `RobotAgent` |
|---|---|---|
| Sensors | Eyes, Antennae, Tarsi, Mandibles | LiDAR |
| Memory | `PathIntegrationMemory`, `CrateResistanceMemory` | `LocationMemory`, `SpatialMemory` |
| Crate interaction | Push, pull (fractional "retreat carry" accumulator for smooth pull speed), or hold | Push only |
| Paired strategy | `HomeAndForageStrategy`, `CrateHelpStrategy` | `SeekCenterStrategy` |

### Sensors (`simulator.sensors`)

SensorManager allows exactly one sensor per SensorCategory, and every sensor reads the world only through the Environment 
interface (GameModel is the sole implementation) — perception never reaches into simulation internals directly.

- RAYCAST — Eyes (ants: a forward cone, e.g. 8 rays / 75px range / 45° FOV) or LiDAR (robots: 8 rays, full 360°, 120px).
Each ray returns a distance and a HitSource (WALL, OBSTACLE, AVATAR, HOME, CRATE, UNCERTAIN, or NONE).
- TOUCH — Tarsi: booleans for inHome plus contact with a generic obstacle, another avatar, a battery, a leaf, or a crate.
- SMELL — Antennae: three sample angles (left / center / right, ±25° spread) per PheromoneType.
- MECHANO — Mandibles: the nearest crate's center/angle, plus which of its 8 grip slots are currently claimed by other avatars.

### Memory (`simulator.memory`)

Belief state is built only from SensorReading + realized displacement (Memory.update(...)) — never by reading GameModel directly.

- SpatialMemory — per-cell log-odds occupancy with hysteresis (separate enter/exit thresholds so cells don't flicker between
UNKNOWN/FREE/BLOCKED), an inflation margin around obstacles, a per-tick "dynamic" layer for other avatars, and frontier
tracking maintained in O(1) per state change for exploration.
- PathIntegrationMemory — running displacement since the avatar was last confirmed at Home. This gives a straight-line vector home.
- CrateResistanceMemory — an EMA of a gripped crate's actual displacement. This signal is used by both crate policies to decide when to give up.
- LocationMemory, HistoryMemory — Used by RobotAgents to remember areas.

### Movement strategies (`simulator.movement`)

All implement MovementStrategy.computeDelta(...):

- RandomWalkStrategy, DriftRightStrategy, UserInputStrategy (WASD) — baseline / manual control.
- SeekCenterStrategy — frontier exploration: A* to the nearest reachable frontier cell in SpatialMemory, with BFS-based 
recovery if the avatar ends up somewhere now believed to be blocked.
- HomeAndForageStrategy — the ant foraging loop, LOST → OUTBOUND → RETURNING → SEARCHING → RETURNING_WITH_FOOD. 
Uses Bug2 wall-following to get home around obstacles, and ACO-style probabilistic pheromone-gradient following
(weighted by concentration^PHEROMONE_ALPHA, not a greedy argmax, so a false peak doesn't trap the whole colony) while searching.
- CrateHelpStrategy — SEARCHING (pheromone-guided approach, sharing obstacle/avatar-yield logic with foraging) → 
WORKING (orbit the crate to reach an assigned grip slot, then push / pull / hold as directed by a CrateDecisionPolicy).

### Pheromone stigmergy (`simulator.pheromone`)

`PheromoneGrid` is a sparse reaction–diffusion field (∂P/∂t = D∇²P − λP + S), stepped once per tick for all three layers:

| Type | Evaporation/tick | Max conc. | Diffusion/tick | Role |
|---|---:|---:|---:|---|
| `HOME_TRAIL` | 0.0004 (slowest decay) | 100 | 0.0144 | Home's constant beacon + ants' trail on the way back, guides lost ants home |
| `LEAF_TRAIL` | 0.0012 | 100 | 0.0432 | Laid on the return trip with food; strength scales with how far into the trip the ant is, so the gradient reads cleanly |
| `CRATE_HELP` | 0.0025 (fastest decay) | 60 | 0.0900 (fastest spread) | Laid by ants actively working a crate, to recruit nearby help |

Deposits are scaled by `realized distance ÷ intended distance` each tick, so an ant that's blocked or straining against 
a crate doesn't lay a full-strength trail (making a high concentration of pheromone on the stuck spot).

### Cooperative crate-pushing

Every avatar has a CrateAction: PUSH (default — walking into a touched crate shoves it), PULL (retreating from a gripped 
crate drags it along), or MOVE (crate treated as rigid, no displacement — used to hold position)

- Physics (Crate.java) — SAT collision resolution against static rects, walls, and avatars; torque from off-center contact
(τ = r × F, scaled, applied to the crate's angle); avatar-vs-crate handled as circle-vs-rotated-box.
- Grip geometry (CrateSlots) — 8 fixed slots, TOP / BOTTOM / LEFT / RIGHT × A/B (the crate is 80px and avatars are 40px, so 
exactly two fit per face without overlap). Shared by Mandibles (occupancy sensing) and CrateHelpStrategy (navigation)
so both agree on identical geometry.
- Decision layer (simulator.movement.policy) — CrateDecisionPolicy is the swappable part: Ants can choose which slot to take, push/pull/hold,
and when to give up.
   - HeuristicCratePolicy — nearest open slot; push vs. pull chosen by the sign of the dot product between the slot's 
     outward normal and the crate→home vector; releases after ~2s (120 ticks) without meaningful progress.
   - PPOCratePolicy — loads a RecurrentPPO (PPO + LSTM, 64 hidden units, 1 layer) policy exported to ONNX and runs it via
     onnxruntime, keeping per-ant recurrent state across ticks. Trained against a PettingZoo environment in Python that 
     copies this same physics — see Prometheus RL/

### World objects (`simulator.obstacles`)
Home (delivery point, HOME_TRAIL pheromone beacon), StaticRectObstacle, MovingRectObstacle (bounces off walls/avatars),
Door + FloorButton (a button opens its linked door while stood on, auto-closes ~5s after release), Leaf (20 HP, bitten 
down over repeated pickup trips, 5 sprite stages), Battery (single-trip pickup), Crate.

### Debug tooling (`simulator.debug`)
SpatialMemoryViewer — one tab per avatar, rendering that avatar's belief grid (UNKNOWN / FREE / BLOCKED, plus the 
inflation halo) at the same scale/origin as the main canvas, so it lines up with where the avatar actually is.  
PheromoneGridViewer — one tab per PheromoneType, concentration rendered as alpha over a fixed base color, with Home's 
outline and avatar positions drawn in for spatial reference.

Both are toggled by constants in RandomMotionGameModular (SPATIAL_MEM_DEBUG_MODE, off by default; PHEROMONE_GRID_DEBUG_MODE,
on by default) and tick alongside the main loop.

### Controls

| Input | Effect |
|---|---|
| Start / Stop | run / pause the sim loop |
| Strategy dropdown | sets the `MovementStrategy` for every avatar |
| Add Static Obstacle | places a rectangular obstacle, 40–150px per side |
| Add a Door / Add a Button | up to 3 of each; every door needs a linked button to open it |
| **R** (while placing a door) | rotate the door's pivot corner |
| Clear Obstacles | removes everything placed except Home and collectibles |
| WASD | manual movement, only under the User Input strategy |
| **M** / **O** / **P** | set every avatar's crate action to `MOVE` / `PUSH` / `PULL` |
| **Esc** | cancel obstacle placement |
| Left click / Right click | confirm / cancel obstacle placement |

## Roadmap

For future development plans, see the README in the `Modular Simulator` folder.

## Support

For questions or assistance, contact:
steven.chang2@mail.mcgill.ca

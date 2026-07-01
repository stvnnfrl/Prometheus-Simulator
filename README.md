# Prometheus-Simulator

Here are a few tasks to do
1) Change UI first - Done (MVC pattern)
2) Make map (correctly with obstacles, buttons, doors etc.) - Done

3) Add Avatars (separation of concern) + sensors for environments state -- (This is so much harder than expected)
- 1. verify that the A* pathfinding works.
     One thing that we notice is that I thought there shouldn't be much freezing / random movement from the avatars, since
     they are always looking for new frontiers to explore.

- 2. Second of all, we can push a crate onto an avatar (the crate slides under the avatar???)

- 3. kalman filter for errors and corrections.
- 4. if we pause and add new obs in the path found by robot, when sensor detect it and deems it to be an invalid path,
     it should replan. (Sensor -> SpatialMemory -> Blocked -> replan()). Invalid path is NOT taken into account right,
     it is important to add this.

- test and add error to lidar

4) Implement the AI for it

5) Add insect agents (later) - Partially done, we still need sensors for them
6) Implement the AI for insects
7) Add stigmergy for pushing the object?
# Prometheus-Simulator

Here are a few tasks to do
1) Change UI first - Done (MVC pattern)
2) Make map (correctly with obstacles, buttons, doors etc.) - Done

3) Add Avatars - Done
Errors worth solving if we got time:
- SeekCenterStrategy: 2 avatars blocking each others path, creating oscillations (the avatar moves up and down and both are stuck).
  This probably has something to do with the dynamicGrid in spatial memory.

We will assume that the LiDAR returns a ray that tells EXACTLY what obstacle it is. (HitSource.java)
For future versions:
- Implement Clustering and classification (DBSCAN to identify groups of points to represent an object).
- Add noise to LiDAR measurements + kalman filter

5) Add insect agents (later) - Partially done, we still need sensors for them
6) Implement the AI for insects

7) Add stigmergy for pushing the object? 

8) Implement the AI for robot agents 


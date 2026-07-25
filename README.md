# Prometheus-Simulator

Here are a few tasks to do
1) Change UI first - Done (MVC pattern)
2) Make map - Done

3) Add Avatars - Done
- Errors worth solving if we got time: <br>
i) SeekCenterStrategy: 2 avatars blocking each others path, creating oscillations (the avatar moves up and down and both are stuck).
  This probably has something to do with the dynamicGrid in spatial memory.


- We will assume that the LiDAR returns a ray that tells EXACTLY what obstacle it is. (HitSource.java)
For future versions:
<br> i) Implement Clustering and classification (DBSCAN to identify groups of points to represent an object).
<br> ii) Add noise to LiDAR measurements + kalman filter

4) Add insect agents (later) - Partially done, we still need sensors for them

5) Implement the AI for insects
6) Add stigmergy for pushing the object?
7) Implement the AI for robot agents 


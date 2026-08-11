# Prometheus-Simulator

Here are a few tasks to do
1) Change UI first - Done (MVC pattern) 


2) Make map - Done


3) Add Avatars - Done
   <b> - Errors worth solving if we got time: </b>  
   i) SeekCenterStrategy: 2 avatars blocking each others path, creating oscillations (the avatar moves up and down and both are stuck).
   This probably has something to do with the dynamicGrid in spatial memory.  
   <b> - For future versions: </b>
   i) Current version assumes that the LiDAR returns a ray that tells EXACTLY what obstacle it is (HitSource.java).
      Implement Clustering and classification (DBSCAN to identify groups of points to represent an object).  
   ii) Add noise to LiDAR measurements + kalman filter


4) Add insect agents - Done (pull Crate + Eyes + Tarsi + PathIntegrationMemory)  
   <b> - For future versions:</b>  
   i) Right now, it is hardcoded that an Ant cannot pick up Battery (and RobotAgent cannot pick up battery). Make it so that
   the Avatar decides if they pick it up through "Touch" sensors (like Tarsi) and not just hardcoded.


5) Implement the AI for insects  
   

6) Add stigmergy - Done (HomeAndForageStrategy + CrateHelpStrategy)  
   <b> - For future versions:</b>  
   i) This is a baseline version for RL training, there may be bugs (Avatars getting stuck at wall, etc.) that are not fixed.

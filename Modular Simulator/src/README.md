# Known issues & possible next steps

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


5) Implement the AI for insects - Done (Recurrent PPO + CrateResistanceMemory)  
   <b> - For future versions:</b>  
   i) The Ants only using PUSH. I believe that this is caused by the fact that the training environment doesn't have obstacle collision
   for the agents. Essentially, the agent can teleport to any CrateSlot it wants even if that slot is inside a wall. The expected
   behavior is that when a Crate is on a wall, the ants should use PULL to get out of there, but this was never seen happening.  
   ii) To get to a free CrateSlot, the Ant orbits around the Crate to reach it, and sometimes, the Ant doesn't reach it because
   (recall that there are two spots A/B per side) an Ant in A blocks the path for another that wants to reach B. A more sophisticated
   pathfinding algorithm might be needed for this (other than orbiting).


6) Add stigmergy - Done (HomeAndForageStrategy + CrateHelpStrategy)  
   <b> - For future versions:</b>  
   i) One bug to fix: for some reason the Ant may sometimes still get stuck at corners when returning home with a Leaf in the
   Bug2 algorithm. There may also be unknown bugs.  
   ii) It would be interesting to add wind.



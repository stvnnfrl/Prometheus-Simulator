package simulator.avatars;

public enum CrateAction {
    MOVE,  // crate treated as rigid - blocks like a static obstacle, no displacement at all
    PUSH,  // default: walking into a touched crate shoves it
    PULL   // adds grip-and-drag: retreating from a touched crate drags it alongd
}

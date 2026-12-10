package server.npc.interpreter;

import server.npc.NpcOrder.Mode;

public interface CommandContext {
    String issue(int groupBase, Mode mode, int destinationBase);
    String list();
    default String history(int groupBase, String action) { throw new IllegalArgumentException("History unavailable"); }
}

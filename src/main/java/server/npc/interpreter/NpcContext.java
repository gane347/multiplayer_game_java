package server.npc.interpreter;

public record NpcContext(boolean baseUnderAttack, boolean enemyVisible,
                         boolean enemyInRange, boolean outsidePatrol,
                         boolean followOrder, boolean huntOrder, boolean captureOrder,
                         double healthPercentage) {}

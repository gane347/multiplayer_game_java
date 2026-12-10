package server.npc.interpreter;

import server.npc.NpcOrder.Mode;

public record MissionExpression(Mode mode, int destinationBase) implements CommandExpression<MissionExpression.Spec> {
    public record Spec(Mode mode, int destinationBase) {}
    @Override public Spec interpret(CommandContext context) { return new Spec(mode, destinationBase); }
}

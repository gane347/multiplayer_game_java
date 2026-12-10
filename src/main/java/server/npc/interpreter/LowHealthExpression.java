package server.npc.interpreter;
public record LowHealthExpression(double threshold) implements Expression {
    @Override public boolean interpret(NpcContext c) { return c.healthPercentage() < threshold; }
}

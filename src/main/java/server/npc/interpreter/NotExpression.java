package server.npc.interpreter;
public record NotExpression(Expression child) implements Expression {
    @Override public boolean interpret(NpcContext c) { return !child.interpret(c); }
}

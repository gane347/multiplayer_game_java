package server.npc.interpreter;
public record AndExpression(Expression left, Expression right) implements Expression {
    @Override public boolean interpret(NpcContext c) { return left.interpret(c) && right.interpret(c); }
}

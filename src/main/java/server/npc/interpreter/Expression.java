package server.npc.interpreter;

public interface Expression {
    boolean interpret(NpcContext context);
}

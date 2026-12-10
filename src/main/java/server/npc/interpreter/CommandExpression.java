package server.npc.interpreter;

public interface CommandExpression<R> {
    R interpret(CommandContext context);
}

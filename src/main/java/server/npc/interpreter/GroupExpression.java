package server.npc.interpreter;

public record GroupExpression(int baseNumber) implements CommandExpression<Integer> {
    @Override public Integer interpret(CommandContext context) { return baseNumber; }
}

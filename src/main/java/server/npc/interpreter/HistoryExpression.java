package server.npc.interpreter;

public record HistoryExpression(GroupExpression group, String action) implements CommandExpression<String> {
    @Override public String interpret(CommandContext context) {
        return context.history(group.interpret(context), action);
    }
}

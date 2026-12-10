package server.npc.interpreter;
public final class ListExpression implements CommandExpression<String> {
    @Override public String interpret(CommandContext context) { return context.list(); }
}

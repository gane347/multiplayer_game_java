package server.npc.interpreter;
public final class HelpExpression implements CommandExpression<String> {
    @Override public String interpret(CommandContext context) { return NpcCommandParser.HELP; }
}

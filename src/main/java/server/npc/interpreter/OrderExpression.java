package server.npc.interpreter;

public record OrderExpression(GroupExpression group, MissionExpression mission) implements CommandExpression<String> {
    @Override public String interpret(CommandContext context) {
        MissionExpression.Spec order = mission.interpret(context);
        return context.issue(group.interpret(context), order.mode(), order.destinationBase());
    }
}

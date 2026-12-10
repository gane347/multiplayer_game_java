package server.npc.interpreter;
public record BehaviorRule(Expression condition, BehaviorAction action) {}

package server.npc.interpreter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;

public final class BehaviorInterpreter {
    private final List<BehaviorRule> rules;
    private final BehaviorAction fallback;
    public BehaviorInterpreter(List<BehaviorRule> rules, BehaviorAction fallback) {
        this.rules = List.copyOf(rules);
        this.fallback = fallback;
    }
    public BehaviorAction interpret(NpcContext context) {
        for (BehaviorRule rule : rules)
            if (rule.condition().interpret(context)) return rule.action();
        return fallback;
    }
    public static BehaviorInterpreter load() {
        String external = System.getProperty("game.npc.rules");
        try {
            if (external != null) return RuleParser.parse(Files.readString(Path.of(external)));
            try (InputStream input = BehaviorInterpreter.class.getResourceAsStream("/npc/npc_rules.txt")) {
                if (input == null) throw new IOException("Missing NPC rule resource");
                return RuleParser.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot load NPC rules: " + e.getMessage(), e);
        }
    }
}

package server.npc.interpreter;

import java.util.Locale;
import server.npc.NpcOrder.Mode;

public final class NpcCommandParser {
    public static final String HELP = """
        /npc list — base numbers and your groups
        /npc all patrol — return to original bases
        /npc 3 patrol 1 — group B3 patrols friendly B1
        /npc all hunt — seek visible opposing players
        /npc 3 follow — escort you and engage nearby enemies
        /npc all capture — take nearest non-owned bases
        /npc 3 capture 4 — take B4
        /npc 3 undo — restore previous order
        /npc 3 redo — reapply undone order
        /npc all history — available undo/redo counts
        Replace all with a group base number (e.g. 3). B3 also works.""";
    public static CommandExpression<String> parse(String line) {
        String[] parts = line.strip().toLowerCase(Locale.ROOT).split("\\s+");
        if (parts.length < 2 || !parts[0].equals("/npc")) throw new IllegalArgumentException("Use /npc help");
        if (parts.length == 2 && parts[1].equals("help")) return new HelpExpression();
        if (parts.length == 2 && parts[1].equals("list")) return new ListExpression();
        if (parts.length < 3 || parts.length > 4) throw new IllegalArgumentException("Use /npc help");
        int group = parts[1].equals("all") ? 0 : base(parts[1]);
        if (parts[2].equals("undo") || parts[2].equals("redo") || parts[2].equals("history")) {
            if (parts.length != 3) throw new IllegalArgumentException("History commands take no destination");
            return new HistoryExpression(new GroupExpression(group), parts[2]);
        }
        Mode mode;
        try { mode = Mode.valueOf(parts[2].toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Unknown order. Use /npc help"); }
        if (parts.length == 4 && mode != Mode.PATROL && mode != Mode.CAPTURE)
            throw new IllegalArgumentException("Only patrol and capture take a destination");
        int destination = parts.length == 4 ? base(parts[3]) : 0;
        return new OrderExpression(new GroupExpression(group), new MissionExpression(mode, destination));
    }
    private static int base(String s) {
        if (s.startsWith("b")) s = s.substring(1);
        if (!s.matches("[1-9][0-9]{0,3}")) throw new IllegalArgumentException("Use a base number such as B3");
        return Integer.parseInt(s);
    }
}

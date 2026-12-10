package server.npc.interpreter;

import java.util.*;
import java.util.regex.*;

/** IF expression THEN action; ELSE action. NOT > AND > OR, parentheses override precedence. */
public final class RuleParser {
    private static final Pattern IF = Pattern.compile("IF\\s+(.+?)\\s+THEN\\s+([A-Z_]+)");
    private static final Pattern TOKEN = Pattern.compile("[A-Z_]+|[0-9]+(?:\\.[0-9]+)?|[()]");
    public static BehaviorInterpreter parse(String source) {
        List<BehaviorRule> rules = new ArrayList<>();
        BehaviorAction fallback = null;
        int lineNo = 0;
        for (String line : source.split("\\R")) {
            lineNo++;
            line = line.split("#", 2)[0].strip().toUpperCase(Locale.ROOT);
            if (line.isEmpty()) continue;
            try {
                if (fallback != null) throw new IllegalArgumentException("ELSE must be last");
                if (line.startsWith("ELSE ")) {
                    fallback = BehaviorAction.valueOf(line.substring(5).strip());
                } else {
                    Matcher m = IF.matcher(line);
                    if (!m.matches()) throw new IllegalArgumentException("Expected IF ... THEN ...");
                    Cursor c = new Cursor(m.group(1));
                    Expression expr = c.or();
                    if (c.has()) throw new IllegalArgumentException("Unexpected token " + c.take());
                    rules.add(new BehaviorRule(expr, BehaviorAction.valueOf(m.group(2))));
                }
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Line " + lineNo + ": " + ex.getMessage(), ex);
            }
        }
        if (fallback == null) throw new IllegalArgumentException("Missing ELSE action");
        return new BehaviorInterpreter(rules, fallback);
    }
    private static final class Cursor {
        private final List<String> tokens = new ArrayList<>();
        private int index;
        Cursor(String source) {
            Matcher m = TOKEN.matcher(source);
            int end = 0;
            while (m.find()) {
                if (!source.substring(end, m.start()).isBlank()) throw new IllegalArgumentException("Invalid expression");
                tokens.add(m.group()); end = m.end();
            }
            if (!source.substring(end).isBlank() || tokens.size() > 128)
                throw new IllegalArgumentException("Invalid or overly long expression");
        }
        boolean has() { return index < tokens.size(); }
        String take() {
            if (!has()) throw new IllegalArgumentException("Unexpected end of expression");
            return tokens.get(index++);
        }
        boolean match(String token) {
            if (has() && tokens.get(index).equals(token)) { index++; return true; }
            return false;
        }
        void require(String token) {
            if (!match(token)) throw new IllegalArgumentException("Expected " + token);
        }
        Expression or() {
            Expression e = and();
            while (match("OR")) e = new OrExpression(e, and());
            return e;
        }
        Expression and() {
            Expression e = unary();
            while (match("AND")) e = new AndExpression(e, unary());
            return e;
        }
        Expression unary() {
            if (match("NOT")) return new NotExpression(unary());
            if (match("(")) { Expression e = or(); require(")"); return e; }
            String name = take();
            if (name.equals("LOW_HEALTH")) {
                require("("); double n = Double.parseDouble(take()); require(")");
                if (n < 0 || n > 100) throw new IllegalArgumentException("Health threshold must be 0–100");
                return new LowHealthExpression(n);
            }
            return ConditionExpression.valueOf(name);
        }
    }
}

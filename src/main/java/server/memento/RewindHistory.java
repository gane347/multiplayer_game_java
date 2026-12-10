package server.memento;

import java.util.ArrayDeque;
import java.util.Deque;

public final class RewindHistory {
    public static final long DELAY_NANOS = 5_000_000_000L;
    private static final long SAMPLE_NANOS = 100_000_000L;
    private record Entry(long time, Memento snapshot) {}
    private final Deque<Entry> entries = new ArrayDeque<>();
    public boolean due(long now) {
        return entries.isEmpty() || now - entries.getLast().time >= SAMPLE_NANOS;
    }
    public void record(long now, Memento snapshot) {
        if (!due(now)) return;
        entries.addLast(new Entry(now, snapshot));
        while (entries.size() > 64 || now - entries.getFirst().time > DELAY_NANOS + 1_000_000_000L)
            entries.removeFirst();
    }
    public Memento at(long now) {
        Entry best = null;
        for (Entry entry : entries) {
            if (now - entry.time >= DELAY_NANOS) best = entry;
            else break;
        }
        return best != null && now - best.time <= DELAY_NANOS + 500_000_000L ? best.snapshot : null;
    }
    public void clear() { entries.clear(); }
}

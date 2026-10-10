package cl.duoc.digitalfix.notify.messaging;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Ultimos resultados de consumo (para GET /api/notify/activity). Memoria acotada. */
@Component
public class ActivityLog {

    private static final int MAX = 200;
    private final Deque<Entry> entries = new ArrayDeque<>();

    public enum Outcome { ACK, RETRY, DLQ, DUPLICATE }

    public record Entry(Instant at, String queue, Outcome outcome, String type, String eventId,
                        String correlationId, int attempt, String detail) {}

    public synchronized void record(Entry entry) {
        entries.addFirst(entry);
        while (entries.size() > MAX) entries.removeLast();
    }

    public synchronized List<Entry> latest(int limit) {
        return new ArrayList<>(entries).subList(0, Math.min(Math.max(limit, 0), entries.size()));
    }
}

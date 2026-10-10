package cl.duoc.digitalfix.notify.messaging;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Idempotencia: recuerda los ultimos eventId procesados con exito. RabbitMQ
 * garantiza entrega "al menos una vez"; si un mensaje llega duplicado (p. ej.
 * el ACK se perdio por una caida de conexion) se confirma sin reprocesar.
 * Memoria acotada (LRU). En produccion se usaria una tabla o Redis.
 */
@Component
public class ProcessedMessageRegistry {

    private static final int MAX_ENTRIES = 10_000;

    private final Set<String> processed = Collections.newSetFromMap(Collections.synchronizedMap(
        new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                return size() > MAX_ENTRIES;
            }
        }));

    public boolean isProcessed(String eventId) {
        return processed.contains(eventId);
    }

    public void markProcessed(String eventId) {
        processed.add(eventId);
    }
}

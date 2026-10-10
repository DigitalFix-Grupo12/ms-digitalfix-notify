package cl.duoc.digitalfix.notify.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/**
 * Envelope comun de los comandos (mismo formato que publica workorders):
 * type, eventId, timestamp, traceId, correlationId, source + payload.
 * simulateFailure es opcional y solo se usa en la demo (ver FailureSimulator).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandEnvelope(
    String type,
    String eventId,
    Instant timestamp,
    String traceId,
    String correlationId,
    String source,
    JsonNode payload,
    String simulateFailure
) {
    public CommandEnvelope withEventId(String id) {
        return new CommandEnvelope(type, id, timestamp, traceId, correlationId, source, payload, simulateFailure);
    }
}

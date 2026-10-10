package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Convierte el cuerpo AMQP en CommandEnvelope y el payload en el record del
 * caso de uso, validandolo con Bean Validation. Todo error de formato es
 * NO recuperable (reintentar un JSON roto nunca va a funcionar).
 */
@Component
public class EnvelopeReader {

    private final ObjectMapper mapper;
    private final Validator validator;

    public EnvelopeReader(ObjectMapper mapper, Validator validator) {
        this.mapper = mapper;
        this.validator = validator;
    }

    public CommandEnvelope read(Message message) {
        CommandEnvelope envelope;
        try {
            envelope = mapper.readValue(message.getBody(), CommandEnvelope.class);
        } catch (IOException ex) {
            throw new NonRecoverableMessageException("JSON invalido: " + firstLine(ex.getMessage()), ex);
        }
        if (envelope == null) {
            throw new NonRecoverableMessageException("Mensaje vacio");
        }
        if (isBlank(envelope.eventId())) {
            String messageId = message.getMessageProperties().getMessageId();
            if (isBlank(messageId)) {
                throw new NonRecoverableMessageException("Falta eventId (necesario para idempotencia)");
            }
            envelope = envelope.withEventId(messageId);
        }
        if (isBlank(envelope.type())) {
            throw new NonRecoverableMessageException("Falta el campo type");
        }
        if (envelope.payload() == null || envelope.payload().isNull()) {
            throw new NonRecoverableMessageException("Falta el campo payload");
        }
        return envelope;
    }

    /** Verifica que el tipo del envelope sea uno de los esperados por la cola. */
    public CommandType requireType(CommandEnvelope envelope, CommandType... accepted) {
        for (CommandType type : accepted) {
            if (type.name().equalsIgnoreCase(envelope.type())) return type;
        }
        throw new NonRecoverableMessageException("Tipo '" + envelope.type() + "' no soportado en esta cola");
    }

    public <T> T payload(CommandEnvelope envelope, Class<T> type) {
        T value;
        try {
            value = mapper.treeToValue(envelope.payload(), type);
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            throw new NonRecoverableMessageException("Payload con formato invalido: " + firstLine(ex.getMessage()), ex);
        }
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            String detail = violations.stream()
                .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .collect(Collectors.joining("; "));
            throw new NonRecoverableMessageException("Payload invalido: " + detail);
        }
        return value;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String firstLine(String s) {
        if (s == null) return "";
        int nl = s.indexOf('\n');
        return nl < 0 ? s : s.substring(0, nl);
    }
}

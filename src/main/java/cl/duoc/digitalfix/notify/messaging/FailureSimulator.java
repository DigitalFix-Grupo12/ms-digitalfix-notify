package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.config.NotifyProperties;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import cl.duoc.digitalfix.notify.messaging.error.RecoverableMessageException;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Solo para la demostracion: permite provocar cada ruta de error enviando
 * "simulateFailure" en el envelope (por ejemplo desde POST /api/rabbit/messages).
 * <ul>
 *   <li>TRANSIENT_ONCE: falla el 1er intento y luego se procesa -> reintento + ACK</li>
 *   <li>TRANSIENT: falla siempre -> reintentos agotados -> NACK -> DLQ</li>
 *   <li>FATAL: error no recuperable -> NACK inmediato -> DLQ</li>
 * </ul>
 * Se desactiva con digitalfix.notify.failure-simulation-enabled=false.
 */
@Component
public class FailureSimulator {

    private final boolean enabled;

    public FailureSimulator(NotifyProperties props) {
        this.enabled = props.failureSimulationEnabled();
    }

    public void apply(CommandEnvelope envelope, int attempt) {
        String mode = envelope.simulateFailure();
        if (!enabled || mode == null || mode.isBlank()) return;
        switch (mode.trim().toUpperCase(Locale.ROOT)) {
            case "TRANSIENT_ONCE" -> {
                if (attempt == 1) throw new RecoverableMessageException("Fallo transitorio simulado (solo 1er intento)");
            }
            case "TRANSIENT" -> throw new RecoverableMessageException("Fallo transitorio simulado (intento " + attempt + ")");
            case "FATAL" -> throw new NonRecoverableMessageException("Fallo no recuperable simulado");
            default -> throw new NonRecoverableMessageException("simulateFailure desconocido: " + mode);
        }
    }
}

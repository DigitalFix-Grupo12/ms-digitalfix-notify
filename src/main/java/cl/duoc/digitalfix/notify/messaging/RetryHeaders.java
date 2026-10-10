package cl.duoc.digitalfix.notify.messaging;

import org.springframework.amqp.core.MessageProperties;

/**
 * Headers propios para el control de reintentos. Se usan headers en vez de
 * la marca "redelivered" porque esta no cuenta intentos.
 */
public final class RetryHeaders {

    /** Reintentos ya realizados (ausente = primera entrega). */
    public static final String RETRY_COUNT = "x-retry-count";
    /** Ultimo error que provoco un reintento (queda visible en la DLQ). */
    public static final String LAST_ERROR = "x-last-error";

    private RetryHeaders() {}

    /** Intento actual, 1-based. */
    public static int attempt(MessageProperties props) {
        Object value = props.getHeader(RETRY_COUNT);
        if (value instanceof Number n) return n.intValue() + 1;
        if (value != null) {
            try {
                return Integer.parseInt(value.toString()) + 1;
            } catch (NumberFormatException ignored) {
                return 1;
            }
        }
        return 1;
    }
}

package cl.duoc.digitalfix.notify.messaging.error;

/**
 * Error transitorio (servidor de correo sin respuesta, disco ocupado, timeout).
 * Decision: reintentar con espera creciente hasta max-attempts; si se agota,
 * basicNack(requeue=false) -> DLQ.
 */
public class RecoverableMessageException extends RuntimeException {
    public RecoverableMessageException(String message) {
        super(message);
    }

    public RecoverableMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}

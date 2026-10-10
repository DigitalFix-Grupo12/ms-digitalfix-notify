package cl.duoc.digitalfix.notify.messaging.error;

/**
 * Error que NO se arregla reintentando: JSON invalido, campos faltantes,
 * tipo de comando desconocido, datos de negocio inconsistentes.
 * Decision: basicNack(requeue=false) -> el broker lo mueve a la DLQ al instante.
 */
public class NonRecoverableMessageException extends RuntimeException {
    public NonRecoverableMessageException(String message) {
        super(message);
    }

    public NonRecoverableMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}

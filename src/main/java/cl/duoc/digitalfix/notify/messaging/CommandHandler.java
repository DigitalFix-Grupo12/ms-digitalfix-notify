package cl.duoc.digitalfix.notify.messaging;

/**
 * Logica de negocio de un consumidor. Debe lanzar
 * NonRecoverableMessageException o RecoverableMessageException para indicar
 * como tratar un fallo; si termina sin excepcion el mensaje se confirma (ACK).
 */
@FunctionalInterface
public interface CommandHandler {
    void handle(CommandEnvelope envelope, DeliveryContext context);
}

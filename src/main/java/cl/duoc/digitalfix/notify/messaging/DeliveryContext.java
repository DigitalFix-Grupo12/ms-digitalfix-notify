package cl.duoc.digitalfix.notify.messaging;

/**
 * Datos de la entrega actual para el handler de negocio.
 *
 * @param queue   cola desde donde se consumio
 * @param attempt numero de intento (1 = primera entrega)
 */
public record DeliveryContext(String queue, int attempt) {}

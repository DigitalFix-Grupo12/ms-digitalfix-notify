package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties;
import cl.duoc.digitalfix.notify.messaging.ActivityLog.Entry;
import cl.duoc.digitalfix.notify.messaging.ActivityLog.Outcome;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import cl.duoc.digitalfix.notify.messaging.error.RecoverableMessageException;
import com.rabbitmq.client.Channel;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;

/**
 * Politica UNICA de confirmacion para todos los consumidores (ACK manual).
 * Los listeners de cada dominio solo aportan la logica de negocio (CommandHandler).
 *
 * <pre>
 *  Resultado del handler            Decision                          Efecto en RabbitMQ
 *  -------------------------------  --------------------------------  -----------------------------------
 *  OK                               basicAck                          se elimina de la cola
 *  eventId ya procesado             basicAck (sin reprocesar)          idempotencia ante duplicados
 *  NonRecoverableMessageException   basicNack(requeue=false)           el broker lo mueve a la DLQ (x-death)
 *  RecoverableMessageException o    intento &lt; max: espera + copia     reintento con x-retry-count = n
 *  error inesperado                   a la misma cola + basicAck
 *                                   intento = max: basicNack(false)    DLQ con x-last-error del ultimo intento
 *  no se pudo publicar el reintento basicNack(requeue=true)            vuelve a la cola: no se pierde
 * </pre>
 *
 * El reintento se hace republicando una copia (en vez de requeue=true) para
 * poder contar intentos y aplicar espera creciente sin bucles infinitos.
 */
@Component
public class ManualAckProcessor {

    private static final Logger log = LoggerFactory.getLogger(ManualAckProcessor.class);
    private static final int MAX_ERROR_LENGTH = 300;

    private final EnvelopeReader reader;
    private final ProcessedMessageRegistry registry;
    private final FailureSimulator simulator;
    private final RabbitTemplate rabbitTemplate;
    private final ActivityLog activity;
    private final MeterRegistry meters;
    private final int maxAttempts;
    private final Duration backoff;

    public ManualAckProcessor(EnvelopeReader reader, ProcessedMessageRegistry registry, FailureSimulator simulator,
                              RabbitTemplate rabbitTemplate, ActivityLog activity, MeterRegistry meters,
                              RabbitTopologyProperties props) {
        this.reader = reader;
        this.registry = registry;
        this.simulator = simulator;
        this.rabbitTemplate = rabbitTemplate;
        this.activity = activity;
        this.meters = meters;
        this.maxAttempts = props.retry().maxAttempts();
        this.backoff = props.retry().backoff();
    }

    public void process(Message message, Channel channel, CommandHandler handler) {
        MessageProperties props = message.getMessageProperties();
        long tag = props.getDeliveryTag();
        String queue = props.getConsumerQueue();
        int attempt = RetryHeaders.attempt(props);
        CommandEnvelope envelope = null;
        try {
            envelope = reader.read(message);
            if (registry.isProcessed(envelope.eventId())) {
                ack(channel, tag);
                outcome(queue, Outcome.DUPLICATE, envelope, attempt, "ya procesado; se confirma sin reprocesar");
                log.warn("[DUPLICADO] cola={} eventId={} -> ACK sin reprocesar", queue, envelope.eventId());
                return;
            }
            simulator.apply(envelope, attempt);
            handler.handle(envelope, new DeliveryContext(queue, attempt));
            registry.markProcessed(envelope.eventId());
            ack(channel, tag);
            outcome(queue, Outcome.ACK, envelope, attempt, null);
            log.info("[ACK] cola={} type={} eventId={} correlationId={} intento={}",
                queue, envelope.type(), envelope.eventId(), envelope.correlationId(), attempt);
        } catch (NonRecoverableMessageException ex) {
            deadLetter(channel, tag, queue, envelope, props, attempt, "NO RECUPERABLE: " + ex.getMessage());
        } catch (RecoverableMessageException ex) {
            retryOrDeadLetter(message, channel, tag, queue, envelope, attempt, ex.getMessage());
        } catch (RuntimeException ex) {
            // Error no clasificado (bug, dependencia caida): se trata como transitorio
            // y se acota con max-attempts, asi nunca queda en bucle.
            log.error("[ERROR-INESPERADO] cola={} eventId={}", queue, idOf(envelope, props), ex);
            retryOrDeadLetter(message, channel, tag, queue, envelope, attempt,
                ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private void retryOrDeadLetter(Message message, Channel channel, long tag, String queue,
                                   CommandEnvelope envelope, int attempt, String error) {
        MessageProperties props = message.getMessageProperties();
        if (attempt >= maxAttempts) {
            deadLetter(channel, tag, queue, envelope, props, attempt,
                "REINTENTOS AGOTADOS (" + attempt + "/" + maxAttempts + "): " + error);
            return;
        }
        Duration wait = backoff.multipliedBy(1L << (attempt - 1));
        log.warn("[REINTENTO] cola={} eventId={} intento={}/{} espera={}ms causa={}",
            queue, idOf(envelope, props), attempt, maxAttempts, wait.toMillis(), error);
        sleep(wait);
        try {
            Message copy = MessageBuilder.fromClonedMessage(message)
                .setHeader(RetryHeaders.RETRY_COUNT, attempt)
                .setHeader(RetryHeaders.LAST_ERROR, truncate(error))
                .build();
            // Exchange por defecto ("") con routing key = nombre de la cola: vuelve
            // a la MISMA cola sin pasar por los exchanges de negocio.
            rabbitTemplate.send("", queue, copy);
            ack(channel, tag);
            outcome(queue, Outcome.RETRY, envelope, attempt, error);
        } catch (AmqpException publishFailure) {
            log.error("[REINTENTO-FALLIDO] no se pudo republicar eventId={}; se devuelve a la cola ({})",
                idOf(envelope, props), publishFailure.getMessage());
            nack(channel, tag, true);
        }
    }

    private void deadLetter(Channel channel, long tag, String queue, CommandEnvelope envelope,
                            MessageProperties props, int attempt, String reason) {
        nack(channel, tag, false);
        outcome(queue, Outcome.DLQ, envelope, attempt, reason);
        log.error("[NACK->DLQ] cola={} eventId={} type={} correlationId={} intento={} motivo={}",
            queue, idOf(envelope, props), envelope != null ? envelope.type() : "?",
            envelope != null ? envelope.correlationId() : props.getCorrelationId(), attempt, reason);
    }

    private static void ack(Channel channel, long tag) {
        try {
            channel.basicAck(tag, false);
        } catch (IOException ex) {
            // El canal se cerro: el broker reentregara el mensaje y la
            // idempotencia evita procesarlo dos veces.
            log.error("[ACK-FALLIDO] deliveryTag={} ({})", tag, ex.getMessage());
        }
    }

    private static void nack(Channel channel, long tag, boolean requeue) {
        try {
            channel.basicNack(tag, false, requeue);
        } catch (IOException ex) {
            log.error("[NACK-FALLIDO] deliveryTag={} requeue={} ({})", tag, requeue, ex.getMessage());
        }
    }

    private void outcome(String queue, Outcome outcome, CommandEnvelope envelope, int attempt, String detail) {
        meters.counter("digitalfix.messages", "queue", String.valueOf(queue), "outcome", outcome.name()).increment();
        activity.record(new Entry(Instant.now(), queue, outcome,
            envelope != null ? envelope.type() : null,
            envelope != null ? envelope.eventId() : null,
            envelope != null ? envelope.correlationId() : null, attempt, detail));
    }

    private static String idOf(CommandEnvelope envelope, MessageProperties props) {
        return envelope != null ? envelope.eventId() : props.getMessageId();
    }

    private static String truncate(String s) {
        return s == null || s.length() <= MAX_ERROR_LENGTH ? s : s.substring(0, MAX_ERROR_LENGTH);
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

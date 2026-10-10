package cl.duoc.digitalfix.notify.dispatch;

import cl.duoc.digitalfix.notify.config.RabbitListenerConfig;
import cl.duoc.digitalfix.notify.messaging.CommandType;
import cl.duoc.digitalfix.notify.messaging.EnvelopeReader;
import cl.duoc.digitalfix.notify.messaging.ManualAckProcessor;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del dominio DESPACHO A TERRENO.
 * Cola: digitalfix.rabbitmq.queues.dispatch.name (q.cmd.dispatch). ACK manual.
 * Recibe DISPATCH_TICKET (via cmd.direct) y DISPATCH_STATUS (via cmd.topic, dispatch.#).
 */
@Component
public class DispatchCommandListener {

    private final ManualAckProcessor processor;
    private final EnvelopeReader reader;
    private final DispatchService dispatchService;

    public DispatchCommandListener(ManualAckProcessor processor, EnvelopeReader reader, DispatchService dispatchService) {
        this.processor = processor;
        this.reader = reader;
        this.dispatchService = dispatchService;
    }

    @RabbitListener(id = "dispatch-consumer",
                    queues = "${digitalfix.rabbitmq.queues.dispatch.name}",
                    containerFactory = RabbitListenerConfig.MANUAL_ACK_FACTORY)
    public void onMessage(Message message, Channel channel) {
        processor.process(message, channel, (envelope, ctx) -> {
            switch (reader.requireType(envelope, CommandType.DISPATCH_TICKET, CommandType.DISPATCH_STATUS)) {
                case DISPATCH_TICKET -> dispatchService.issue(reader.payload(envelope, DispatchTicketCommand.class));
                case DISPATCH_STATUS -> dispatchService.updateStatus(reader.payload(envelope, DispatchStatusCommand.class));
                default -> throw new IllegalStateException("tipo validado por requireType");
            }
        });
    }
}

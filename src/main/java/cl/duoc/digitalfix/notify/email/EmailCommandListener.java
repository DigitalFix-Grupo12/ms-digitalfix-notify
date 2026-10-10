package cl.duoc.digitalfix.notify.email;

import cl.duoc.digitalfix.notify.config.RabbitListenerConfig;
import cl.duoc.digitalfix.notify.messaging.CommandType;
import cl.duoc.digitalfix.notify.messaging.EnvelopeReader;
import cl.duoc.digitalfix.notify.messaging.ManualAckProcessor;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del dominio NOTIFICACIONES AL CLIENTE.
 * Cola: digitalfix.rabbitmq.queues.email.name (q.cmd.email). ACK manual.
 */
@Component
public class EmailCommandListener {

    private final ManualAckProcessor processor;
    private final EnvelopeReader reader;
    private final EmailService emailService;

    public EmailCommandListener(ManualAckProcessor processor, EnvelopeReader reader, EmailService emailService) {
        this.processor = processor;
        this.reader = reader;
        this.emailService = emailService;
    }

    @RabbitListener(id = "email-consumer",
                    queues = "${digitalfix.rabbitmq.queues.email.name}",
                    containerFactory = RabbitListenerConfig.MANUAL_ACK_FACTORY)
    public void onMessage(Message message, Channel channel) {
        processor.process(message, channel, (envelope, ctx) -> {
            reader.requireType(envelope, CommandType.EMAIL);
            EmailCommand cmd = reader.payload(envelope, EmailCommand.class);
            emailService.send(cmd, envelope.correlationId());
        });
    }
}

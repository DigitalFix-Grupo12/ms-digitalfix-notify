package cl.duoc.digitalfix.notify.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Contenedor de listeners con ACK MANUAL. Los consumidores reciben el
 * Channel y deciden explicitamente basicAck / basicNack (ver ManualAckProcessor).
 *
 * - defaultRequeueRejected=false: si algo escapa al manejo explicito, el
 *   mensaje NO vuelve a la cola en bucle; va a la DLQ.
 * - missingQueuesFatal=false: el servicio arranca aunque el broker este
 *   caido y se reconecta solo cuando vuelve.
 */
@Configuration
public class RabbitListenerConfig {

    public static final String MANUAL_ACK_FACTORY = "manualAckContainerFactory";

    @Bean(name = MANUAL_ACK_FACTORY)
    public SimpleRabbitListenerContainerFactory manualAckContainerFactory(
            ConnectionFactory connectionFactory,
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            RabbitTopologyProperties props) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(props.consumer().prefetch());
        factory.setConcurrentConsumers(props.consumer().concurrency());
        factory.setDefaultRequeueRejected(false);
        factory.setMissingQueuesFatal(false);
        factory.setAutoStartup(props.consumer().autoStartup());
        return factory;
    }
}

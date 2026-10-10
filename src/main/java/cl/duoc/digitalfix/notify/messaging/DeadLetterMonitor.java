package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vigila las DLQ: cuando cambia la cantidad de mensajes muertos lo deja en el
 * log (WARN). Los mensajes permanecen en la DLQ para analisis y reproceso
 * (POST /api/rabbit/queues/{dlq}/replay en ms-digitalfix-rabbit-admin).
 */
@Component
@ConditionalOnProperty(prefix = "digitalfix.rabbitmq.dlq-monitor", name = "enabled", havingValue = "true")
public class DeadLetterMonitor {

    private static final Logger log = LoggerFactory.getLogger(DeadLetterMonitor.class);

    private final AmqpAdmin admin;
    private final RabbitTopologyProperties props;
    private final Map<String, Integer> lastDepth = new ConcurrentHashMap<>();

    public DeadLetterMonitor(AmqpAdmin admin, RabbitTopologyProperties props) {
        this.admin = admin;
        this.props = props;
    }

    @Scheduled(initialDelayString = "${digitalfix.rabbitmq.dlq-monitor.interval-ms}",
               fixedDelayString = "${digitalfix.rabbitmq.dlq-monitor.interval-ms}")
    public void check() {
        for (String dlq : props.deadLetterQueues()) {
            try {
                QueueInformation info = admin.getQueueInfo(dlq);
                int depth = info == null ? 0 : info.getMessageCount();
                Integer previous = lastDepth.put(dlq, depth);
                if (previous == null || previous != depth) {
                    if (depth > 0) {
                        log.warn("[DLQ-MONITOR] {} tiene {} mensaje(s) sin procesar", dlq, depth);
                    } else if (previous != null) {
                        log.info("[DLQ-MONITOR] {} vacia", dlq);
                    }
                }
            } catch (AmqpException ex) {
                log.debug("[DLQ-MONITOR] broker no disponible: {}", ex.getMessage());
                return;
            }
        }
    }
}

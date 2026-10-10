package cl.duoc.digitalfix.notify.report;

import cl.duoc.digitalfix.notify.config.RabbitListenerConfig;
import cl.duoc.digitalfix.notify.messaging.CommandType;
import cl.duoc.digitalfix.notify.messaging.EnvelopeReader;
import cl.duoc.digitalfix.notify.messaging.ManualAckProcessor;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumidor del dominio DOCUMENTOS (informe tecnico / certificado PDF).
 * Cola: digitalfix.rabbitmq.queues.report.name (q.cmd.report). ACK manual.
 */
@Component
public class ReportCommandListener {

    private final ManualAckProcessor processor;
    private final EnvelopeReader reader;
    private final WorkReportService reportService;

    public ReportCommandListener(ManualAckProcessor processor, EnvelopeReader reader, WorkReportService reportService) {
        this.processor = processor;
        this.reader = reader;
        this.reportService = reportService;
    }

    @RabbitListener(id = "report-consumer",
                    queues = "${digitalfix.rabbitmq.queues.report.name}",
                    containerFactory = RabbitListenerConfig.MANUAL_ACK_FACTORY)
    public void onMessage(Message message, Channel channel) {
        processor.process(message, channel, (envelope, ctx) -> {
            reader.requireType(envelope, CommandType.WORK_REPORT);
            reportService.generate(reader.payload(envelope, WorkReportCommand.class), envelope.correlationId());
        });
    }
}

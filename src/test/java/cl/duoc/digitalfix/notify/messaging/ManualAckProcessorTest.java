package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.config.NotifyProperties;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.Consumer;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.DlqMonitor;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.Exchanges;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.QueueRoute;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.Retry;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.UseCase;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import cl.duoc.digitalfix.notify.messaging.error.RecoverableMessageException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rabbitmq.client.Channel;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Decisiones de confirmacion: ACK, reintento, NACK -> DLQ, duplicados. */
class ManualAckProcessorTest {

    private static final long TAG = 42L;
    private static final String QUEUE = "q.cmd.email";

    private Channel channel;
    private RabbitTemplate template;
    private ActivityLog activity;
    private ManualAckProcessor processor;

    @BeforeEach
    void setUp() {
        channel = mock(Channel.class);
        template = mock(RabbitTemplate.class);
        activity = new ActivityLog();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        EnvelopeReader reader = new EnvelopeReader(mapper, Validation.buildDefaultValidatorFactory().getValidator());
        QueueRoute route = new QueueRoute("q", "q.dlq", "k", "k.*");
        RabbitTopologyProperties props = new RabbitTopologyProperties(
            new Exchanges("cmd.direct", "cmd.topic", "cmd.dead.dlx"),
            Map.of(UseCase.EMAIL, route, UseCase.DISPATCH, route, UseCase.REPORT, route),
            new Consumer(5, 1, false), new Retry(3, Duration.ZERO), new DlqMonitor(false, 30000));
        processor = new ManualAckProcessor(reader, new ProcessedMessageRegistry(),
            new FailureSimulator(new NotifyProperties("/tmp", true)), template, activity, new SimpleMeterRegistry(), props);
    }

    private static Message message(String json, Integer retryCount) {
        MessageProperties p = new MessageProperties();
        p.setDeliveryTag(TAG);
        p.setConsumerQueue(QUEUE);
        if (retryCount != null) p.setHeader(RetryHeaders.RETRY_COUNT, retryCount);
        return new Message(json.getBytes(StandardCharsets.UTF_8), p);
    }

    private static String envelope(String eventId, String simulate) {
        return """
            {"type":"EMAIL","eventId":"%s","correlationId":"orden-1","payload":{"orderId":1}%s}
            """.formatted(eventId, simulate == null ? "" : ",\"simulateFailure\":\"" + simulate + "\"");
    }

    @Test
    void procesadoOkHaceAck() throws Exception {
        processor.process(message(envelope("e1", null), null), channel, (env, ctx) -> {});
        verify(channel).basicAck(TAG, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
        assertThat(activity.latest(1).get(0).outcome()).isEqualTo(ActivityLog.Outcome.ACK);
    }

    @Test
    void jsonInvalidoVaDirectoALaDlqSinReintentar() throws Exception {
        processor.process(message("{esto no es json", null), channel, (env, ctx) -> {});
        verify(channel).basicNack(TAG, false, false);
        verifyNoInteractions(template);
    }

    @Test
    void errorNoRecuperableHaceNackSinRequeue() throws Exception {
        processor.process(message(envelope("e2", null), null), channel, (env, ctx) -> {
            throw new NonRecoverableMessageException("destinatario invalido");
        });
        verify(channel).basicNack(TAG, false, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
        assertThat(activity.latest(1).get(0).detail()).contains("NO RECUPERABLE");
    }

    @Test
    void errorRecuperableRepublicaConContadorYConfirmaElOriginal() throws Exception {
        processor.process(message(envelope("e3", null), null), channel, (env, ctx) -> {
            throw new RecoverableMessageException("smtp timeout");
        });
        ArgumentCaptor<Message> copy = ArgumentCaptor.forClass(Message.class);
        verify(template).send(eq(""), eq(QUEUE), copy.capture());
        assertThat((Integer) copy.getValue().getMessageProperties().getHeader(RetryHeaders.RETRY_COUNT)).isEqualTo(1);
        assertThat((String) copy.getValue().getMessageProperties().getHeader(RetryHeaders.LAST_ERROR)).contains("smtp timeout");
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void reintentosAgotadosVanALaDlq() throws Exception {
        processor.process(message(envelope("e4", null), 2), channel, (env, ctx) -> {
            assertThat(ctx.attempt()).isEqualTo(3);
            throw new RecoverableMessageException("sigue fallando");
        });
        verify(channel).basicNack(TAG, false, false);
        verifyNoInteractions(template);
        assertThat(activity.latest(1).get(0).detail()).contains("REINTENTOS AGOTADOS (3/3)");
    }

    @Test
    void siNoSePuedeRepublicarElReintentoVuelveALaCola() throws Exception {
        doThrow(new AmqpConnectException(new ConnectException("down"))).when(template)
            .send(anyString(), anyString(), any(Message.class));
        processor.process(message(envelope("e5", null), null), channel, (env, ctx) -> {
            throw new RecoverableMessageException("x");
        });
        verify(channel).basicNack(TAG, false, true);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void errorInesperadoSeTrataComoRecuperable() throws Exception {
        processor.process(message(envelope("e6", null), null), channel, (env, ctx) -> {
            throw new IllegalStateException("bug");
        });
        verify(template).send(eq(""), eq(QUEUE), any(Message.class));
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void mensajeDuplicadoSeConfirmaSinReprocesar() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        processor.process(message(envelope("dup", null), null), channel, (env, ctx) -> calls.incrementAndGet());
        processor.process(message(envelope("dup", null), null), channel, (env, ctx) -> calls.incrementAndGet());
        assertThat(calls).hasValue(1);
        verify(channel, org.mockito.Mockito.times(2)).basicAck(TAG, false);
        assertThat(activity.latest(1).get(0).outcome()).isEqualTo(ActivityLog.Outcome.DUPLICATE);
    }

    @Test
    void simulacionTransientOnceFallaSoloElPrimerIntento() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        processor.process(message(envelope("s1", "TRANSIENT_ONCE"), null), channel, (env, ctx) -> calls.incrementAndGet());
        processor.process(message(envelope("s1", "TRANSIENT_ONCE"), 1), channel, (env, ctx) -> calls.incrementAndGet());
        assertThat(calls).hasValue(1);
        verify(template).send(eq(""), eq(QUEUE), any(Message.class));
    }

    @Test
    void simulacionFatalVaALaDlq() throws Exception {
        processor.process(message(envelope("s2", "FATAL"), null), channel, (env, ctx) -> {});
        verify(channel).basicNack(TAG, false, false);
    }
}

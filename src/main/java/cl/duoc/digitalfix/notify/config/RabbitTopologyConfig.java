package cl.duoc.digitalfix.notify.config;

import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.QueueRoute;
import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.UseCase;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declaracion de la topologia RabbitMQ (beans Exchange, Queue y Binding).
 * RabbitAdmin (auto-configurado por Spring Boot) los crea en el broker al
 * conectarse; la declaracion es idempotente.
 *
 * <pre>
 *                      email.send                       ┌───────────────┐  rechazo/NACK  ┌─────────────────┐
 *   cmd.direct ───────────────────────────────────────▶ │ q.cmd.email   │ ─────────────▶ │ q.cmd.email.dlq │
 *   cmd.topic  ── email.* ───────────────────────────▶  └───────────────┘   cmd.dead.dlx └─────────────────┘
 *
 *   cmd.direct ── dispatch.ticket ──▶ q.cmd.dispatch ──(DLX)──▶ q.cmd.dispatch.dlq
 *   cmd.topic  ── dispatch.#      ──▶ q.cmd.dispatch
 *
 *   cmd.direct ── report.gen      ──▶ q.cmd.report   ──(DLX)──▶ q.cmd.report.dlq
 *   cmd.topic  ── report.*        ──▶ q.cmd.report
 * </pre>
 *
 * Cada cola principal lleva x-dead-letter-exchange = cmd.dead.dlx y
 * x-dead-letter-routing-key = nombre de su DLQ: cuando un consumidor hace
 * basicNack(requeue=false) el broker mueve el mensaje a la DLQ correspondiente.
 */
@Configuration
public class RabbitTopologyConfig {

    @Bean
    public Declarables commandExchanges(RabbitTopologyProperties props) {
        return new Declarables(
            ExchangeBuilder.directExchange(props.exchanges().direct()).durable(true).build(),
            ExchangeBuilder.topicExchange(props.exchanges().topic()).durable(true).build(),
            ExchangeBuilder.directExchange(props.exchanges().deadLetter()).durable(true).build());
    }

    /** Caso de uso EMAIL: q.cmd.email + q.cmd.email.dlq. */
    @Bean
    public Declarables emailMessaging(RabbitTopologyProperties props) {
        return useCase(props, UseCase.EMAIL);
    }

    /** Caso de uso DISPATCH: q.cmd.dispatch + q.cmd.dispatch.dlq. */
    @Bean
    public Declarables dispatchMessaging(RabbitTopologyProperties props) {
        return useCase(props, UseCase.DISPATCH);
    }

    /** Caso de uso REPORT: q.cmd.report + q.cmd.report.dlq. */
    @Bean
    public Declarables reportMessaging(RabbitTopologyProperties props) {
        return useCase(props, UseCase.REPORT);
    }

    /** Cola principal + DLQ y sus 3 bindings (direct, topic, dead-letter). */
    static Declarables useCase(RabbitTopologyProperties props, UseCase useCase) {
        QueueRoute route = props.queue(useCase);
        DirectExchange direct = new DirectExchange(props.exchanges().direct());
        TopicExchange topic = new TopicExchange(props.exchanges().topic());
        DirectExchange deadLetter = new DirectExchange(props.exchanges().deadLetter());

        Queue main = QueueBuilder.durable(route.name())
            .deadLetterExchange(props.exchanges().deadLetter())
            .deadLetterRoutingKey(route.dlq())
            .build();
        Queue dlq = QueueBuilder.durable(route.dlq()).build();

        Binding byDirect = BindingBuilder.bind(main).to(direct).with(route.directKey());
        Binding byTopic = BindingBuilder.bind(main).to(topic).with(route.topicPattern());
        Binding toDlq = BindingBuilder.bind(dlq).to(deadLetter).with(route.dlq());

        return new Declarables(main, dlq, byDirect, byTopic, toDlq);
    }
}

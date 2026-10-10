package cl.duoc.digitalfix.notify.config;

import cl.duoc.digitalfix.notify.config.RabbitTopologyProperties.UseCase;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** La topologia declarada coincide con el caso: 3 colas + 3 DLQ, bindings direct/topic/DLX. */
@SpringBootTest
@ActiveProfiles("test")
class RabbitTopologyConfigTest {

    @Autowired
    private RabbitTopologyProperties props;

    @Autowired
    private List<Declarables> declarables;

    @Test
    void declaraTresColasPrincipalesYSusDlq() {
        List<String> queues = declarables.stream().flatMap(d -> d.getDeclarablesByType(Queue.class).stream())
            .map(Queue::getName).toList();
        assertThat(queues).containsExactlyInAnyOrder(
            "q.cmd.email", "q.cmd.email.dlq", "q.cmd.dispatch", "q.cmd.dispatch.dlq", "q.cmd.report", "q.cmd.report.dlq");
    }

    @Test
    void colaPrincipalApuntaASuDlqMedianteElDeadLetterExchange() {
        Declarables email = RabbitTopologyConfig.useCase(props, UseCase.EMAIL);
        Queue main = email.getDeclarablesByType(Queue.class).stream()
            .filter(q -> q.getName().equals("q.cmd.email")).findFirst().orElseThrow();
        assertThat(main.isDurable()).isTrue();
        assertThat(main.getArguments())
            .containsEntry("x-dead-letter-exchange", "cmd.dead.dlx")
            .containsEntry("x-dead-letter-routing-key", "q.cmd.email.dlq");
    }

    @Test
    void cadaColaTieneBindingDirectTopicYDlq() {
        Declarables dispatch = RabbitTopologyConfig.useCase(props, UseCase.DISPATCH);
        assertThat(dispatch.getDeclarablesByType(Binding.class))
            .extracting(Binding::getExchange, Binding::getRoutingKey, Binding::getDestination)
            .containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple("cmd.direct", "dispatch.ticket", "q.cmd.dispatch"),
                org.assertj.core.groups.Tuple.tuple("cmd.topic", "dispatch.#", "q.cmd.dispatch"),
                org.assertj.core.groups.Tuple.tuple("cmd.dead.dlx", "q.cmd.dispatch.dlq", "q.cmd.dispatch.dlq"));
    }
}

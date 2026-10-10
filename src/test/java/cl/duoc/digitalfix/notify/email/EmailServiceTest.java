package cl.duoc.digitalfix.notify.email;

import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailServiceTest {

    private final List<EmailMessage> sent = new ArrayList<>();
    private final EmailService service = new EmailService(sent::add);

    @Test
    void tecnicoEnCaminoIncluyeTecnicoYDescripcion() {
        EmailMessage m = service.send(new EmailCommand(5L, "ana@test.cl", "enroute", "EN_DESPLAZAMIENTO", "tec1",
            "Falla en tablero"), "orden-5");
        assertThat(m.subject()).isEqualTo("Tecnico en camino - orden #5");
        assertThat(m.body()).contains("tec1").contains("Falla en tablero");
        assertThat(sent).hasSize(1);
    }

    @Test
    void plantillaDesconocidaEsNoRecuperable() {
        assertThatThrownBy(() -> service.send(new EmailCommand(5L, "a@b.cl", "PROMO", null, null, null), "c"))
            .isInstanceOf(NonRecoverableMessageException.class);
        assertThat(sent).isEmpty();
    }
}

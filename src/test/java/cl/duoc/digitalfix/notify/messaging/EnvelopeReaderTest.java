package cl.duoc.digitalfix.notify.messaging;

import cl.duoc.digitalfix.notify.email.EmailCommand;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvelopeReaderTest {

    private final EnvelopeReader reader = new EnvelopeReader(new ObjectMapper().registerModule(new JavaTimeModule()),
        Validation.buildDefaultValidatorFactory().getValidator());

    private static Message msg(String json, String messageId) {
        MessageProperties p = new MessageProperties();
        p.setMessageId(messageId);
        return new Message(json.getBytes(StandardCharsets.UTF_8), p);
    }

    @Test
    void usaMessageIdCuandoElEnvelopeNoTraeEventId() {
        CommandEnvelope env = reader.read(msg("{\"type\":\"EMAIL\",\"payload\":{}}", "mid-1"));
        assertThat(env.eventId()).isEqualTo("mid-1");
    }

    @Test
    void sinIdentificadorEsNoRecuperable() {
        assertThatThrownBy(() -> reader.read(msg("{\"type\":\"EMAIL\",\"payload\":{}}", null)))
            .isInstanceOf(NonRecoverableMessageException.class).hasMessageContaining("eventId");
    }

    @Test
    void payloadInvalidoDetallaLosCampos() {
        CommandEnvelope env = reader.read(msg(
            "{\"type\":\"EMAIL\",\"eventId\":\"e\",\"payload\":{\"orderId\":-1,\"to\":\"no-es-email\",\"template\":\"\"}}", null));
        assertThatThrownBy(() -> reader.payload(env, EmailCommand.class))
            .isInstanceOf(NonRecoverableMessageException.class)
            .hasMessageContaining("orderId").hasMessageContaining("template").hasMessageContaining("to");
    }

    @Test
    void tipoNoEsperadoEnLaColaEsNoRecuperable() {
        CommandEnvelope env = reader.read(msg("{\"type\":\"WORK_REPORT\",\"eventId\":\"e\",\"payload\":{}}", null));
        assertThatThrownBy(() -> reader.requireType(env, CommandType.EMAIL))
            .isInstanceOf(NonRecoverableMessageException.class).hasMessageContaining("WORK_REPORT");
    }
}

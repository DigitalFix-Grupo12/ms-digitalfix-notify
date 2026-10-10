package cl.duoc.digitalfix.notify.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Simula el envio: deja el email y la notificacion push en el log. */
@Component
public class LoggingEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailGateway.class);

    @Override
    public void send(EmailMessage m) {
        log.info("[EMAIL] para={} asunto=\"{}\" cuerpo=\"{}\" ({})", m.to(), m.subject(), m.body(), m.correlationId());
        log.info("[PUSH]  para={} \"{}\"", m.to(), m.subject());
    }
}

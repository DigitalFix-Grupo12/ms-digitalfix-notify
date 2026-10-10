package cl.duoc.digitalfix.notify.email;

import org.springframework.stereotype.Service;

/** Arma el email segun la plantilla y lo entrega al gateway. */
@Service
public class EmailService {

    private final EmailGateway gateway;

    public EmailService(EmailGateway gateway) {
        this.gateway = gateway;
    }

    public EmailMessage send(EmailCommand cmd, String correlationId) {
        EmailTemplate template = EmailTemplate.from(cmd.template());
        EmailMessage message = new EmailMessage(cmd.to(), template.subject(cmd), template.body(cmd), correlationId);
        gateway.send(message);
        return message;
    }
}

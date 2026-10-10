package cl.duoc.digitalfix.notify.email;

/**
 * Canal de salida de email/push. Implementaciones: LoggingEmailGateway (demo).
 * Una implementacion real (SES/SMTP) debe lanzar RecoverableMessageException
 * ante timeouts y NonRecoverableMessageException ante destinatarios rechazados.
 */
public interface EmailGateway {
    void send(EmailMessage message);
}

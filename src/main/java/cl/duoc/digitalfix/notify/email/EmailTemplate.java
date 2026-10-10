package cl.duoc.digitalfix.notify.email;

import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;

import java.util.Locale;

/** Plantillas de email/push al cliente segun el hito de la orden. */
public enum EmailTemplate {
    CREATED("Recibimos tu orden #%d", "Tu solicitud \"%s\" fue registrada. Te avisaremos cuando asignemos un tecnico."),
    ASSIGNED("Orden #%d asignada", "El tecnico %2$s fue asignado a tu orden \"%1$s\"."),
    ENROUTE("Tecnico en camino - orden #%d", "El tecnico %2$s va en camino para atender \"%1$s\"."),
    CLOSED("Orden #%d cerrada", "El trabajo \"%s\" fue completado. Adjuntamos el certificado de trabajo."),
    CANCELLED("Orden #%d cancelada", "Tu orden \"%s\" fue cancelada.");

    private final String subject;
    private final String body;

    EmailTemplate(String subject, String body) {
        this.subject = subject;
        this.body = body;
    }

    public static EmailTemplate from(String value) {
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new NonRecoverableMessageException("Plantilla de email desconocida: " + value);
        }
    }

    public String subject(EmailCommand cmd) {
        return subject.formatted(cmd.orderId());
    }

    public String body(EmailCommand cmd) {
        String descripcion = cmd.descripcion() == null ? "(sin descripcion)" : cmd.descripcion();
        String tecnico = cmd.tecnicoId() == null ? "(por asignar)" : cmd.tecnicoId();
        return body.formatted(descripcion, tecnico);
    }
}

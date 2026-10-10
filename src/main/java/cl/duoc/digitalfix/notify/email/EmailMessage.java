package cl.duoc.digitalfix.notify.email;

public record EmailMessage(String to, String subject, String body, String correlationId) {}

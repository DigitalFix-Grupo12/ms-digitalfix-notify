package cl.duoc.digitalfix.notify.messaging;

/** Valores validos del campo "type" del envelope. */
public enum CommandType {
    EMAIL,
    DISPATCH_TICKET,
    DISPATCH_STATUS,
    WORK_REPORT
}

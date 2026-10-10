package cl.duoc.digitalfix.notify.dispatch;

import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tickets de despacho a terreno (uno por orden). Emitir dos veces el mismo
 * ticket es idempotente. Estado en memoria: el servicio no tiene base de datos.
 */
@Service
public class DispatchService {

    private static final Logger log = LoggerFactory.getLogger(DispatchService.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final Map<Long, DispatchTicket> tickets = new ConcurrentHashMap<>();

    public DispatchTicket issue(DispatchTicketCommand cmd) {
        DispatchTicket ticket = tickets.compute(cmd.orderId(), (id, existing) -> existing != null
            ? existing
            : new DispatchTicket("DSP-%s-%06d".formatted(DAY.format(Instant.now()), id), id, cmd.tecnicoId(),
                cmd.clienteId(), cmd.descripcion(), "ASIGNADA", Instant.now()));
        log.info("[TICKET] {} orden #{} -> tecnico={} cliente={} trabajo=\"{}\"",
            ticket.code(), ticket.orderId(), ticket.tecnicoId(), ticket.clienteId(), ticket.descripcion());
        return ticket;
    }

    public DispatchTicket updateStatus(DispatchStatusCommand cmd) {
        if (cmd.tecnicoId() == null && !tickets.containsKey(cmd.orderId())) {
            throw new NonRecoverableMessageException("Orden #" + cmd.orderId() + " sin ticket ni tecnico asignado");
        }
        DispatchTicket current = tickets.computeIfAbsent(cmd.orderId(), id -> {
            // El estado vive en memoria: si el servicio se reinicio se reconstruye el ticket.
            log.warn("[TICKET] orden #{} sin ticket previo (reinicio del servicio); se reconstruye", id);
            return new DispatchTicket("DSP-%s-%06d".formatted(DAY.format(Instant.now()), id), id, cmd.tecnicoId(),
                null, null, "ASIGNADA", Instant.now());
        });
        DispatchTicket updated = current.withStatus(cmd.status());
        tickets.put(cmd.orderId(), updated);
        log.info("[TICKET] {} orden #{} estado {} -> {}", updated.code(), updated.orderId(), current.status(), updated.status());
        return updated;
    }

    public Collection<DispatchTicket> all() {
        return tickets.values();
    }
}

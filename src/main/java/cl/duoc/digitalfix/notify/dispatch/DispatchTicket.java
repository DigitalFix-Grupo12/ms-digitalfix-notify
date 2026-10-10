package cl.duoc.digitalfix.notify.dispatch;

import java.time.Instant;

public record DispatchTicket(String code, Long orderId, String tecnicoId, String clienteId,
                             String descripcion, String status, Instant updatedAt) {

    DispatchTicket withStatus(String newStatus) {
        return new DispatchTicket(code, orderId, tecnicoId, clienteId, descripcion, newStatus, Instant.now());
    }
}

package cl.duoc.digitalfix.notify.dispatch;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Payload DISPATCH_STATUS: avance del ticket (EN_DESPLAZAMIENTO, EN_EJECUCION, CERRADA, CANCELADA). */
public record DispatchStatusCommand(
    @NotNull @Positive Long orderId,
    String tecnicoId,
    @NotBlank String status
) {}

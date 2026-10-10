package cl.duoc.digitalfix.notify.dispatch;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Payload DISPATCH_TICKET: emitir ticket de despacho a terreno. */
public record DispatchTicketCommand(
    @NotNull @Positive Long orderId,
    @NotBlank String tecnicoId,
    @NotBlank String clienteId,
    String descripcion
) {}

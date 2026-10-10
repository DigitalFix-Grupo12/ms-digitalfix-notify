package cl.duoc.digitalfix.notify.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Payload de un comando EMAIL (cola q.cmd.email). */
public record EmailCommand(
    @NotNull @Positive Long orderId,
    @NotBlank @Email String to,
    @NotBlank String template,
    String status,
    String tecnicoId,
    String descripcion
) {}

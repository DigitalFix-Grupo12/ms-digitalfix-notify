package cl.duoc.digitalfix.notify.report;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;

/** Payload WORK_REPORT: datos del certificado de trabajo (PDF). */
public record WorkReportCommand(
    @NotNull @Positive Long orderId,
    @NotBlank String clienteId,
    String tecnicoId,
    @NotBlank String descripcion,
    @NotNull Instant createdAt,
    @NotNull Instant closedAt,
    String closedBy
) {}

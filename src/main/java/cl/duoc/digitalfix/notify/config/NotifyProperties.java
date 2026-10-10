package cl.duoc.digitalfix.notify.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Parametros de negocio del servicio (no de mensajeria). */
@Validated
@ConfigurationProperties(prefix = "digitalfix.notify")
public record NotifyProperties(
    @NotBlank String reportsDir,
    boolean failureSimulationEnabled
) {}

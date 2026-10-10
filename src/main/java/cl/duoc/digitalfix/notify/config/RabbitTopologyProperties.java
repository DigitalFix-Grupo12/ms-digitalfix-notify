package cl.duoc.digitalfix.notify.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Nombres y parametros de mensajeria (prefijo digitalfix.rabbitmq en
 * application.yml). Ninguna otra clase contiene nombres de colas,
 * exchanges o routing keys: todas los obtienen de aqui.
 */
@Validated
@ConfigurationProperties(prefix = "digitalfix.rabbitmq")
public record RabbitTopologyProperties(
    @Valid @NotNull Exchanges exchanges,
    @NotNull Map<UseCase, @Valid QueueRoute> queues,
    @Valid @NotNull Consumer consumer,
    @Valid @NotNull Retry retry,
    @Valid @NotNull DlqMonitor dlqMonitor
) {

    public RabbitTopologyProperties {
        Map<UseCase, QueueRoute> copy = new EnumMap<>(UseCase.class);
        if (queues != null) copy.putAll(queues);
        queues = copy;
        for (UseCase useCase : UseCase.values()) {
            if (!queues.containsKey(useCase)) {
                throw new IllegalStateException("Falta digitalfix.rabbitmq.queues."
                    + useCase.name().toLowerCase() + " en application.yml");
            }
        }
    }

    public QueueRoute queue(UseCase useCase) {
        return queues.get(useCase);
    }

    public List<String> deadLetterQueues() {
        return Arrays.stream(UseCase.values()).map(u -> queue(u).dlq()).toList();
    }

    /** Casos de uso de mensajeria del sistema (uno por cola principal). */
    public enum UseCase {
        /** Email/push al cliente (asignada, tecnico en camino, cerrada...). */
        EMAIL,
        /** Ticket de despacho / orden de terreno al tecnico. */
        DISPATCH,
        /** Generacion de PDF (informe tecnico o certificado de trabajo). */
        REPORT
    }

    public record Exchanges(@NotBlank String direct, @NotBlank String topic, @NotBlank String deadLetter) {}

    /**
     * @param name         cola principal
     * @param dlq          cola de mensajes muertos asociada
     * @param directKey    routing key exacta en el exchange direct
     * @param topicPattern patron en el exchange topic (* = una palabra, # = cero o mas)
     */
    public record QueueRoute(@NotBlank String name, @NotBlank String dlq,
                             @NotBlank String directKey, @NotBlank String topicPattern) {}

    public record Consumer(@Min(1) @Max(250) int prefetch, @Min(1) @Max(10) int concurrency, boolean autoStartup) {}

    /**
     * @param maxAttempts intentos totales ante un error recuperable antes de enviar a la DLQ
     * @param backoff     espera antes del 2do intento; se duplica en cada intento siguiente
     */
    public record Retry(@Min(1) @Max(10) int maxAttempts, @NotNull Duration backoff) {}

    public record DlqMonitor(boolean enabled, @Min(1000) long intervalMs) {}
}

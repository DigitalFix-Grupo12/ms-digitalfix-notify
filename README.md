# ms-digitalfix-notify (puerto 8086)

[![CI](https://github.com/DigitalFix-Grupo12/ms-digitalfix-notify/actions/workflows/ci.yml/badge.svg)](https://github.com/DigitalFix-Grupo12/ms-digitalfix-notify/actions/workflows/ci.yml)

Consumidor RabbitMQ de DigitalFix (sin base de datos). Procesa los comandos asíncronos que publica
`ms-digitalfix-workorders` y es **dueño de la topología**: declara exchanges, colas, DLQ y bindings al conectarse.

| Cola | Propósito | Binding direct (`cmd.direct`) | Binding topic (`cmd.topic`) | DLQ |
|---|---|---|---|---|
| `q.cmd.email` | Email/push al cliente (creada, asignada, en camino, cerrada, cancelada) | `email.send` | `email.*` | `q.cmd.email.dlq` |
| `q.cmd.dispatch` | Ticket de despacho y avance en terreno para el técnico | `dispatch.ticket` | `dispatch.#` | `q.cmd.dispatch.dlq` |
| `q.cmd.report` | Certificado de trabajo en PDF al cerrar la orden | `report.gen` | `report.*` | `q.cmd.report.dlq` |

Cada cola principal tiene `x-dead-letter-exchange = cmd.dead.dlx` y `x-dead-letter-routing-key = <su DLQ>`.

## Estructura

```
config/      RabbitTopologyProperties  nombres centralizados (application.yml, digitalfix.rabbitmq)
             RabbitTopologyConfig      beans Queue/Exchange/Binding por caso de uso
             RabbitListenerConfig      contenedor con ACK MANUAL
messaging/   ManualAckProcessor        politica unica de ACK / reintento / NACK -> DLQ
             EnvelopeReader            lectura y validacion del envelope y del payload
             ProcessedMessageRegistry  idempotencia por eventId
             DeadLetterMonitor         informa en el log la profundidad de las DLQ
email/       EmailCommandListener      @RabbitListener q.cmd.email     -> EmailService
dispatch/    DispatchCommandListener   @RabbitListener q.cmd.dispatch  -> DispatchService
report/      ReportCommandListener     @RabbitListener q.cmd.report    -> WorkReportService (PDF)
```

## Confirmación de mensajes y errores

| Resultado | Decisión | Efecto |
|---|---|---|
| Procesado OK | `basicAck` | sale de la cola |
| `eventId` ya procesado | `basicAck` sin reprocesar | idempotencia ante reentregas |
| Error **no recuperable** (JSON inválido, payload inválido, tipo desconocido) | `basicNack(requeue=false)` | el broker lo mueve a la DLQ al instante |
| Error **recuperable** (timeout, IO) o inesperado, intento < 3 | espera 2 s, 4 s… y republica una copia con `x-retry-count` + `basicAck` | reintento contado, sin bucles |
| Reintentos agotados (3/3) | `basicNack(requeue=false)` | DLQ con `x-last-error` |
| No se pudo republicar el reintento | `basicNack(requeue=true)` | vuelve a la cola, no se pierde |

Los mensajes quedan en la DLQ para análisis; se reprocesan con `POST /api/rabbit/queues/{dlq}/replay`
(`ms-digitalfix-rabbit-admin`) después de corregir la causa.

### Simulación de fallas (demo)

Con `FAILURE_SIMULATION_ENABLED=true` (por defecto) el envelope acepta `"simulateFailure"`:
`TRANSIENT_ONCE` (falla el primer intento y se recupera), `TRANSIENT` (agota reintentos → DLQ) y `FATAL` (NACK inmediato → DLQ).

## Ejecutar

```powershell
# Cluster RabbitMQ local (digitalfix-infra/mq): docker compose up -d
mvn clean package
java -jar target/ms-digitalfix-notify-0.0.1-SNAPSHOT.jar
```

| Variable | Default |
|---|---|
| `RABBITMQ_ADDRESSES` | `localhost:5672,localhost:5673` (los 2 nodos) |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `digitalfix` / `digitalfix` |
| `REPORTS_DIR` | `${java.io.tmpdir}/digitalfix-reports` |
| `FAILURE_SIMULATION_ENABLED` | `true` |

Consulta interna: `GET /api/notify/activity` (últimos ACK / reintentos / DLQ) y `GET /api/notify/tickets`.
Métricas: `GET /actuator/metrics/digitalfix.messages`.

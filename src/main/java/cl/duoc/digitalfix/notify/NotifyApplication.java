package cl.duoc.digitalfix.notify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ms-digitalfix-notify: consumidor RabbitMQ (sin base de datos).
 * Procesa los comandos asincronos que publica ms-digitalfix-workorders:
 * email/push al cliente, ticket de despacho al tecnico y PDF de informe.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class NotifyApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotifyApplication.class, args);
    }
}

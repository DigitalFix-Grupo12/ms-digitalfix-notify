package cl.duoc.digitalfix.notify.report;

import cl.duoc.digitalfix.notify.config.NotifyProperties;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkReportServiceTest {

    @TempDir
    Path dir;

    @Test
    void generaPdfDelCertificado() throws Exception {
        WorkReportService service = new WorkReportService(new NotifyProperties(dir.toString(), false));
        Path pdf = service.generate(new WorkReportCommand(9L, "ana@test", "tec1", "Cambio de automatico",
            Instant.parse("2026-10-10T10:00:00Z"), Instant.parse("2026-10-10T12:30:00Z"), "sup@test"), "orden-9");
        assertThat(pdf.getFileName().toString()).isEqualTo("certificado-orden-9.pdf");
        byte[] head = new byte[4];
        try (var in = Files.newInputStream(pdf)) {
            assertThat(in.read(head)).isEqualTo(4);
        }
        assertThat(new String(head)).isEqualTo("%PDF");
    }

    @Test
    void fechasInconsistentesSonNoRecuperables() {
        WorkReportService service = new WorkReportService(new NotifyProperties(dir.toString(), false));
        assertThatThrownBy(() -> service.generate(new WorkReportCommand(9L, "ana@test", null, "x",
            Instant.parse("2026-10-10T12:00:00Z"), Instant.parse("2026-10-10T10:00:00Z"), null), "orden-9"))
            .isInstanceOf(NonRecoverableMessageException.class);
    }
}

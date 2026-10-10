package cl.duoc.digitalfix.notify.report;

import cl.duoc.digitalfix.notify.config.NotifyProperties;
import cl.duoc.digitalfix.notify.messaging.error.NonRecoverableMessageException;
import cl.duoc.digitalfix.notify.messaging.error.RecoverableMessageException;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Genera el certificado de trabajo en PDF. Se escribe primero a un archivo
 * temporal y luego se renombra: un reintento nunca deja un PDF a medias.
 */
@Service
public class WorkReportService {

    private static final Logger log = LoggerFactory.getLogger(WorkReportService.class);
    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm").withZone(ZoneId.of("America/Santiago"));

    private final Path outputDir;

    public WorkReportService(NotifyProperties props) {
        this.outputDir = Path.of(props.reportsDir());
    }

    public Path generate(WorkReportCommand cmd, String correlationId) {
        if (cmd.closedAt().isBefore(cmd.createdAt())) {
            throw new NonRecoverableMessageException("closedAt anterior a createdAt en la orden #" + cmd.orderId());
        }
        Path target = outputDir.resolve("certificado-orden-%d.pdf".formatted(cmd.orderId()));
        try {
            Files.createDirectories(outputDir);
            Path tmp = Files.createTempFile(outputDir, "orden-" + cmd.orderId() + "-", ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                write(cmd, out);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | DocumentException ex) {
            // Disco lleno, permisos, FS no disponible: puede resolverse solo -> reintento
            throw new RecoverableMessageException("No se pudo escribir el PDF: " + ex.getMessage(), ex);
        }
        log.info("[PDF] certificado de la orden #{} generado en {} ({})", cmd.orderId(), target.toAbsolutePath(), correlationId);
        return target;
    }

    private static void write(WorkReportCommand cmd, OutputStream out) throws DocumentException {
        Document doc = new Document();
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("DigitalFix - Certificado de trabajo", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18)));
        doc.add(new Paragraph("Orden de trabajo #" + cmd.orderId(), FontFactory.getFont(FontFactory.HELVETICA, 12, Font.ITALIC)));
        doc.add(new Paragraph(" "));
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        row(table, "Cliente", cmd.clienteId());
        row(table, "Tecnico", cmd.tecnicoId() == null ? "-" : cmd.tecnicoId());
        row(table, "Trabajo realizado", cmd.descripcion());
        row(table, "Creada", FMT.format(cmd.createdAt()));
        row(table, "Cerrada", FMT.format(cmd.closedAt()));
        Duration d = Duration.between(cmd.createdAt(), cmd.closedAt());
        row(table, "Tiempo de resolucion", "%d h %02d min".formatted(d.toHours(), d.toMinutesPart()));
        row(table, "Cerrada por", cmd.closedBy() == null ? "-" : cmd.closedBy());
        doc.add(table);
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Documento generado automaticamente por ms-digitalfix-notify.",
            FontFactory.getFont(FontFactory.HELVETICA, 9)));
        doc.close();
    }

    private static void row(PdfPTable table, String label, String value) {
        table.addCell(new Paragraph(label, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10)));
        table.addCell(new Paragraph(value, FontFactory.getFont(FontFactory.HELVETICA, 10)));
    }
}

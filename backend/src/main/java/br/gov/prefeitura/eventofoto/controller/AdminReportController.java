package br.gov.prefeitura.eventofoto.controller;

import br.gov.prefeitura.eventofoto.domain.CitizenPhotoRecord;
import br.gov.prefeitura.eventofoto.repository.CitizenPhotoRecordRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private static final ZoneId EVENT_ZONE = ZoneId.of("America/Sao_Paulo");
    private final CitizenPhotoRecordRepository recordRepository;

    public AdminReportController(CitizenPhotoRecordRepository recordRepository) {
        this.recordRepository = recordRepository;
    }

    public record StaffBreakdownDto(String userId, String userName, String userEmail, long totalPhotos, long whatsappSentCount) {}
    public record ReportSummaryDto(long totalPhotos, long totalCitizens, long whatsappSentCount, List<StaffBreakdownDto> byStaff) {}
    public record PagedRecordsDto(List<PhotoRecordController.RecordDto> items, long totalElements, int totalPages, int page) {}

    @GetMapping("/summary")
    public ReportSummaryDto getSummary(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate
    ) {
        Instant start = startDate != null ? startDate.atStartOfDay(EVENT_ZONE).toInstant() : Instant.EPOCH;
        Instant end = endDate != null ? endDate.plusDays(1).atStartOfDay(EVENT_ZONE).toInstant() : Instant.parse("2100-01-01T00:00:00Z");

        List<Object[]> rows = userId != null
                ? recordRepository.aggregateBySingleStaff(userId, start, end)
                : recordRepository.aggregateAllStaff(start, end);
        List<StaffBreakdownDto> breakdown = rows.stream()
                .map(r -> new StaffBreakdownDto(
                        r[0].toString(),
                        (String) r[1],
                        (String) r[2],
                        ((Number) r[3]).longValue(),
                        r[4] != null ? ((Number) r[4]).longValue() : 0L
                ))
                .toList();

        long totalPhotos = breakdown.stream().mapToLong(StaffBreakdownDto::totalPhotos).sum();
        long sentCount = breakdown.stream().mapToLong(StaffBreakdownDto::whatsappSentCount).sum();

        return new ReportSummaryDto(totalPhotos, totalPhotos, sentCount, breakdown);
    }

    @Transactional(readOnly = true)
    @GetMapping("/records")
    public PagedRecordsDto getRecords(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Instant start = startDate != null ? startDate.atStartOfDay(EVENT_ZONE).toInstant() : Instant.EPOCH;
        Instant end = endDate != null ? endDate.plusDays(1).atStartOfDay(EVENT_ZONE).toInstant() : Instant.parse("2100-01-01T00:00:00Z");
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : "";

        Page<CitizenPhotoRecord> result = userId != null
                ? recordRepository.findFilteredByUser(userId, start, end, cleanSearch, PageRequest.of(page, Math.min(size, 100)))
                : recordRepository.findFilteredAll(start, end, cleanSearch, PageRequest.of(page, Math.min(size, 100)));

        List<PhotoRecordController.RecordDto> items = result.getContent().stream()
                .map(PhotoRecordController::toDtoStatic)
                .toList();

        return new PagedRecordsDto(items, result.getTotalElements(), result.getTotalPages(), result.getNumber());
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate
    ) {
        Instant start = startDate != null ? startDate.atStartOfDay(EVENT_ZONE).toInstant() : Instant.EPOCH;
        Instant end = endDate != null ? endDate.plusDays(1).atStartOfDay(EVENT_ZONE).toInstant() : Instant.parse("2100-01-01T00:00:00Z");

        Page<CitizenPhotoRecord> result = userId != null
                ? recordRepository.findFilteredByUser(userId, start, end, "", PageRequest.of(0, 5000))
                : recordRepository.findFilteredAll(start, end, "", PageRequest.of(0, 5000));

        StringBuilder sb = new StringBuilder();
        sb.append("ID,Cidadao,WhatsApp,Funcionario,Moldura,StatusWhatsAppCidadao,StatusWhatsAppPrefeitura,DataHora\n");
        for (CitizenPhotoRecord r : result.getContent()) {
            sb.append(csvEscape(r.getId().toString())).append(',')
              .append(csvEscape(r.getCitizenName())).append(',')
              .append(csvEscape(r.getCitizenWhatsapp())).append(',')
              .append(csvEscape(r.getCreatedBy().getName())).append(',')
              .append(csvEscape(r.getTemplate().getName())).append(',')
              .append(csvEscape(r.getCitizenWhatsappStatus().name())).append(',')
              .append(csvEscape(r.getPrefeituraWhatsappStatus().name())).append(',')
              .append(csvEscape(r.getCreatedAt().toString())).append('\n');
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=relatorio-evento.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String csvEscape(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}

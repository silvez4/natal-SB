package br.gov.prefeitura.eventofoto.controller;

import br.gov.prefeitura.eventofoto.domain.AppUser;
import br.gov.prefeitura.eventofoto.domain.CitizenPhotoRecord;
import br.gov.prefeitura.eventofoto.domain.PhotoTemplate;
import br.gov.prefeitura.eventofoto.repository.AppUserRepository;
import br.gov.prefeitura.eventofoto.repository.CitizenPhotoRecordRepository;
import br.gov.prefeitura.eventofoto.repository.PhotoTemplateRepository;
import br.gov.prefeitura.eventofoto.service.ImageCompositionService;
import br.gov.prefeitura.eventofoto.service.StorageService;
import br.gov.prefeitura.eventofoto.service.WhatsAppService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/records")
public class PhotoRecordController {

    private final CitizenPhotoRecordRepository recordRepository;
    private final PhotoTemplateRepository templateRepository;
    private final AppUserRepository userRepository;
    private final ImageCompositionService imageService;
    private final StorageService storageService;
    private final WhatsAppService whatsAppService;

    public PhotoRecordController(
            CitizenPhotoRecordRepository recordRepository,
            PhotoTemplateRepository templateRepository,
            AppUserRepository userRepository,
            ImageCompositionService imageService,
            StorageService storageService,
            WhatsAppService whatsAppService
    ) {
        this.recordRepository = recordRepository;
        this.templateRepository = templateRepository;
        this.userRepository = userRepository;
        this.imageService = imageService;
        this.storageService = storageService;
        this.whatsAppService = whatsAppService;
    }

    public record RecordDto(
            String id,
            String citizenName,
            String citizenWhatsapp,
            String templateName,
            String createdByName,
            String createdById,
            String citizenWhatsappStatus,
            String prefeituraWhatsappStatus,
            String whatsappErrorMessage,
            String whatsappSentAt,
            String createdAt
    ) {}

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RecordDto createRecord(
            @RequestParam("citizenName") String citizenName,
            @RequestParam("citizenWhatsapp") String citizenWhatsapp,
            @RequestParam("photo") MultipartFile photo,
            @AuthenticationPrincipal UserDetails principal
    ) throws IOException {
        if (citizenName == null || citizenName.trim().length() < 3) {
            throw new IllegalArgumentException("Informe o nome completo do cidadão.");
        }
        String normalizedPhone = WhatsAppService.normalizeBrazilPhone(citizenWhatsapp);
        if (normalizedPhone.length() < 12 || normalizedPhone.length() > 14) {
            throw new IllegalArgumentException("Número de WhatsApp inválido. Informe DDD + número.");
        }

        PhotoTemplate activeTemplate = templateRepository.findFirstByActiveTrue()
                .orElseThrow(() -> new IllegalStateException("Nenhuma moldura ativa configurada."));
        AppUser staffUser = userRepository.findByEmailIgnoreCase(principal.getUsername()).orElseThrow();

        byte[] templateBytes = storageService.load(activeTemplate.getStorageKey());
        byte[] finalJpeg = imageService.composePhotoWithTemplate(photo.getBytes(), templateBytes);

        String filename = UUID.randomUUID() + ".jpg";
        String storageKey = storageService.save("photos", filename, finalJpeg);

        CitizenPhotoRecord record = new CitizenPhotoRecord();
        record.setCitizenName(citizenName.trim());
        record.setCitizenWhatsapp(normalizedPhone);
        record.setFinalPhotoStorageKey(storageKey);
        record.setTemplate(activeTemplate);
        record.setCreatedBy(staffUser);

        return toDto(recordRepository.save(record));
    }

    @Transactional
    @PostMapping("/{id}/send-whatsapp")
    public RecordDto sendWhatsapp(@PathVariable UUID id) throws IOException {
        CitizenPhotoRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Registro não encontrado."));

        byte[] jpegBytes = storageService.load(record.getFinalPhotoStorageKey());
        WhatsAppService.SendResult result = whatsAppService.sendPhotoToCitizenAndPrefeitura(
                record.getCitizenWhatsapp(),
                record.getCitizenName(),
                jpegBytes
        );

        record.setCitizenWhatsappStatus(result.citizenStatus());
        record.setPrefeituraWhatsappStatus(result.prefeituraStatus());
        String errMsg = result.errorMessage();
        if (errMsg != null && errMsg.length() > 480) {
            errMsg = errMsg.substring(0, 480) + "...";
        }
        record.setWhatsappErrorMessage(errMsg);
        record.setWhatsappSentAt(Instant.now());

        return toDto(recordRepository.save(record));
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> getFinalPhoto(@PathVariable UUID id) throws IOException {
        CitizenPhotoRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Foto não encontrada."));
        byte[] bytes = storageService.load(record.getFinalPhotoStorageKey());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .body(bytes);
    }

    @GetMapping("/my-recent")
    public List<RecordDto> myRecent(@AuthenticationPrincipal UserDetails principal) {
        AppUser user = userRepository.findByEmailIgnoreCase(principal.getUsername()).orElseThrow();
        return recordRepository.findFilteredByUser(
                        user.getId(),
                        Instant.EPOCH,
                        Instant.parse("2100-01-01T00:00:00Z"),
                        "",
                        PageRequest.of(0, 15)
                )
                .getContent()
                .stream()
                .map(this::toDto)
                .toList();
    }

    public static RecordDto toDtoStatic(CitizenPhotoRecord r) {
        return new RecordDto(
                r.getId().toString(),
                r.getCitizenName(),
                r.getCitizenWhatsapp(),
                r.getTemplate().getName(),
                r.getCreatedBy().getName(),
                r.getCreatedBy().getId().toString(),
                r.getCitizenWhatsappStatus().name(),
                r.getPrefeituraWhatsappStatus().name(),
                r.getWhatsappErrorMessage(),
                r.getWhatsappSentAt() != null ? r.getWhatsappSentAt().toString() : null,
                r.getCreatedAt().toString()
        );
    }

    private RecordDto toDto(CitizenPhotoRecord r) {
        return toDtoStatic(r);
    }
}

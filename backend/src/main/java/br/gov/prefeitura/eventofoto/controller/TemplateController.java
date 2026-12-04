package br.gov.prefeitura.eventofoto.controller;

import br.gov.prefeitura.eventofoto.domain.AppUser;
import br.gov.prefeitura.eventofoto.domain.PhotoTemplate;
import br.gov.prefeitura.eventofoto.repository.AppUserRepository;
import br.gov.prefeitura.eventofoto.repository.CitizenPhotoRecordRepository;
import br.gov.prefeitura.eventofoto.repository.PhotoTemplateRepository;
import br.gov.prefeitura.eventofoto.service.ImageCompositionService;
import br.gov.prefeitura.eventofoto.service.StorageService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class TemplateController {

    private final PhotoTemplateRepository templateRepository;
    private final CitizenPhotoRecordRepository recordRepository;
    private final AppUserRepository userRepository;
    private final ImageCompositionService imageService;
    private final StorageService storageService;

    public TemplateController(
            PhotoTemplateRepository templateRepository,
            CitizenPhotoRecordRepository recordRepository,
            AppUserRepository userRepository,
            ImageCompositionService imageService,
            StorageService storageService
    ) {
        this.templateRepository = templateRepository;
        this.recordRepository = recordRepository;
        this.userRepository = userRepository;
        this.imageService = imageService;
        this.storageService = storageService;
    }

    public record TemplateDto(String id, String name, int width, int height, boolean active, String createdAt) {}

    @GetMapping("/templates/active")
    public TemplateDto getActiveTemplate() {
        PhotoTemplate tpl = templateRepository.findFirstByActiveTrue()
                .orElseThrow(() -> new IllegalArgumentException("Nenhuma moldura ativa encontrada."));
        return toDto(tpl);
    }

    @GetMapping("/templates/active/image")
    public ResponseEntity<byte[]> getActiveTemplateImage() throws IOException {
        PhotoTemplate tpl = templateRepository.findFirstByActiveTrue()
                .orElseThrow(() -> new IllegalArgumentException("Nenhuma moldura ativa encontrada."));
        byte[] bytes = storageService.load(tpl.getStorageKey());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(bytes);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/templates")
    public List<TemplateDto> listTemplates() {
        return templateRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/templates/{id}/image")
    public ResponseEntity<byte[]> getTemplateImage(@PathVariable UUID id) throws IOException {
        PhotoTemplate tpl = templateRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Moldura não encontrada."));
        byte[] bytes = storageService.load(tpl.getStorageKey());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(bytes);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping(value = "/admin/templates", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TemplateDto uploadAndActivate(
            @RequestParam("name") String name,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails principal
    ) throws IOException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Informe o nome da moldura.");
        }
        byte[] bytes = file.getBytes();
        ImageCompositionService.PngValidationResult dims = imageService.validatePngTemplate(bytes);

        AppUser admin = userRepository.findByEmailIgnoreCase(principal.getUsername()).orElseThrow();
        String filename = UUID.randomUUID() + ".png";
        String key = storageService.save("templates", filename, bytes);

        deactivateAll();

        PhotoTemplate tpl = new PhotoTemplate();
        tpl.setName(name.trim());
        tpl.setStorageKey(key);
        tpl.setWidth(dims.width());
        tpl.setHeight(dims.height());
        tpl.setActive(true);
        tpl.setUploadedBy(admin);
        return toDto(templateRepository.save(tpl));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/templates/{id}/activate")
    public TemplateDto activate(@PathVariable UUID id) {
        PhotoTemplate target = templateRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Moldura não encontrada."));
        deactivateAll();
        target.setActive(true);
        return toDto(templateRepository.save(target));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/admin/templates/{id}")
    public ResponseEntity<Void> deleteTemplate(@PathVariable UUID id) {
        PhotoTemplate target = templateRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Moldura não encontrada."));
        if (target.isActive()) {
            throw new IllegalArgumentException("Não é possível excluir a moldura ativa. Ative outra moldura primeiro.");
        }
        if (recordRepository.existsByTemplateId(id)) {
            throw new IllegalArgumentException("Esta moldura já foi usada em fotos registradas e não pode ser excluída.");
        }
        storageService.delete(target.getStorageKey());
        templateRepository.delete(target);
        return ResponseEntity.noContent().build();
    }

    private void deactivateAll() {
        List<PhotoTemplate> all = templateRepository.findAll();
        for (PhotoTemplate t : all) {
            if (t.isActive()) {
                t.setActive(false);
                templateRepository.save(t);
            }
        }
    }

    private TemplateDto toDto(PhotoTemplate t) {
        return new TemplateDto(
                t.getId().toString(),
                t.getName(),
                t.getWidth(),
                t.getHeight(),
                t.isActive(),
                t.getCreatedAt().toString()
        );
    }
}

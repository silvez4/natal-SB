package br.gov.prefeitura.eventofoto.config;

import br.gov.prefeitura.eventofoto.domain.AppUser;
import br.gov.prefeitura.eventofoto.domain.PhotoTemplate;
import br.gov.prefeitura.eventofoto.domain.Role;
import br.gov.prefeitura.eventofoto.repository.AppUserRepository;
import br.gov.prefeitura.eventofoto.repository.PhotoTemplateRepository;
import br.gov.prefeitura.eventofoto.service.ImageCompositionService;
import br.gov.prefeitura.eventofoto.service.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppUserRepository userRepository;
    private final PhotoTemplateRepository templateRepository;
    private final PasswordEncoder passwordEncoder;
    private final ImageCompositionService imageService;
    private final StorageService storageService;

    @Value("${app.seed.admin-name}")
    private String adminName;
    @Value("${app.seed.admin-email}")
    private String adminEmail;
    @Value("${app.seed.admin-password}")
    private String adminPassword;

    @Value("${app.seed.staff-name}")
    private String staffName;
    @Value("${app.seed.staff-email}")
    private String staffEmail;
    @Value("${app.seed.staff-password}")
    private String staffPassword;

    public DataSeeder(
            AppUserRepository userRepository,
            PhotoTemplateRepository templateRepository,
            PasswordEncoder passwordEncoder,
            ImageCompositionService imageService,
            StorageService storageService
    ) {
        this.userRepository = userRepository;
        this.templateRepository = templateRepository;
        this.passwordEncoder = passwordEncoder;
        this.imageService = imageService;
        this.storageService = storageService;
    }

    @Override
    public void run(String... args) throws Exception {
        AppUser admin = userRepository.findByEmailIgnoreCase(adminEmail).orElseGet(() -> {
            AppUser u = new AppUser();
            u.setName(adminName);
            u.setEmail(adminEmail);
            u.setPasswordHash(passwordEncoder.encode(adminPassword));
            u.setRole(Role.ADMIN);
            u.setActive(true);
            log.info("Usuário ADMIN inicial criado: {}", adminEmail);
            return userRepository.save(u);
        });

        if (!userRepository.existsByEmailIgnoreCase(staffEmail)) {
            AppUser staff = new AppUser();
            staff.setName(staffName);
            staff.setEmail(staffEmail);
            staff.setPasswordHash(passwordEncoder.encode(staffPassword));
            staff.setRole(Role.STAFF);
            staff.setActive(true);
            userRepository.save(staff);
            log.info("Usuário STAFF inicial criado: {}", staffEmail);
        }

        if (templateRepository.findFirstByActiveTrue().isEmpty()) {
            byte[] defaultPng = imageService.createDefaultFramePng();
            String key = storageService.save("templates", "default-frame.png", defaultPng);
            PhotoTemplate tpl = new PhotoTemplate();
            tpl.setName("Moldura Padrão - Natal Encantado");
            tpl.setStorageKey(key);
            tpl.setWidth(1080);
            tpl.setHeight(1350);
            tpl.setActive(true);
            tpl.setUploadedBy(admin);
            templateRepository.save(tpl);
            log.info("Moldura PNG padrão criada e ativada.");
        }
    }
}

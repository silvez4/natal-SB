package br.gov.prefeitura.eventofoto.controller;

import br.gov.prefeitura.eventofoto.domain.AppUser;
import br.gov.prefeitura.eventofoto.domain.Role;
import br.gov.prefeitura.eventofoto.repository.AppUserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserController(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 120) String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotNull Role role
    ) {}

    public record UserDto(String id, String name, String email, String role, boolean active, String createdAt) {}

    @GetMapping
    public List<UserDto> listUsers() {
        return userRepository.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    @PostMapping
    public UserDto createUser(@Valid @RequestBody CreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Já existe um funcionário cadastrado com este e-mail.");
        }
        AppUser u = new AppUser();
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setRole(req.role());
        u.setActive(true);
        return toDto(userRepository.save(u));
    }

    @PatchMapping("/{id}/toggle-active")
    public UserDto toggleActive(@PathVariable UUID id) {
        AppUser u = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        u.setActive(!u.isActive());
        return toDto(userRepository.save(u));
    }

    private UserDto toDto(AppUser u) {
        return new UserDto(
                u.getId().toString(),
                u.getName(),
                u.getEmail(),
                u.getRole().name(),
                u.isActive(),
                u.getCreatedAt().toString()
        );
    }
}

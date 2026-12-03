package br.gov.prefeitura.eventofoto.controller;

import br.gov.prefeitura.eventofoto.domain.AppUser;
import br.gov.prefeitura.eventofoto.repository.AppUserRepository;
import br.gov.prefeitura.eventofoto.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthenticationManager authManager;
    private final AppUserRepository userRepository;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authManager, AppUserRepository userRepository, JwtService jwtService) {
        this.authManager = authManager;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record UserInfo(String id, String name, String email, String role) {}
    public record LoginResponse(String token, UserInfo user) {}

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        authManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password())
        );
        AppUser user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow();
        String token = jwtService.generateToken(user);
        return new LoginResponse(token, toInfo(user));
    }

    @GetMapping("/auth/me")
    public UserInfo me(@AuthenticationPrincipal UserDetails principal) {
        AppUser user = userRepository.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow();
        return toInfo(user);
    }

    private UserInfo toInfo(AppUser user) {
        return new UserInfo(
                user.getId().toString(),
                user.getName(),
                user.getEmail(),
                user.getRole().name()
        );
    }
}

package com.clinicpro.api;

import com.clinicpro.audit.AuditService;
import com.clinicpro.domain.AppUser;
import com.clinicpro.repo.UserRepository;
import com.clinicpro.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                          JwtService jwtService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Dtos.LoginRequest request,
                                   HttpServletRequest httpRequest) {
        AppUser user = userRepository.findByUsername(request.username().trim()).orElse(null);
        boolean ok = user != null && user.isActive()
                && passwordEncoder.matches(request.password(), user.getPasswordHash());
        if (!ok) {
            // Every failed attempt is audited (unknown user, wrong password, or deactivated account).
            auditService.log(user != null ? user.getId() : null, request.username(),
                    "LOGIN", null, httpRequest, false);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "INVALID_CREDENTIALS"));
        }
        auditService.log(user.getId(), user.getUsername(), "LOGIN", null, httpRequest, true);
        String token = jwtService.generateToken(user);
        return ResponseEntity.ok(new Dtos.LoginResponse(token, Dtos.UserDto.from(user)));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        AppUser user = userRepository.findByUsername(authentication.getName()).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "UNKNOWN_USER"));
        }
        return ResponseEntity.ok(Dtos.UserDto.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(Authentication authentication, HttpServletRequest httpRequest) {
        AppUser user = userRepository.findByUsername(authentication.getName()).orElse(null);
        auditService.log(user != null ? user.getId() : null, authentication.getName(),
                "LOGOUT", null, httpRequest, true);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}

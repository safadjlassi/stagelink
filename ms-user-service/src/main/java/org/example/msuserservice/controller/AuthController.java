package org.example.msuserservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.msuserservice.dto.*;
import org.example.msuserservice.entity.*;
import org.example.msuserservice.repository.*;
import org.example.msuserservice.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentRepo;
    private final CompanyProfileRepository companyRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @PostMapping("/users")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        if (req.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Inscription ADMIN interdite");
        }
        if (userRepository.existsByEmail(req.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé");
        }

        User user = User.builder()
                .email(req.getEmail())
                .password(passwordEncoder.encode(req.getPassword()))
                .fullName(req.getFullName())
                .role(req.getRole())
                .build();
        user = userRepository.save(user);

        Long companyId = null;
        if (req.getRole() == Role.STUDENT) {
            studentRepo.save(StudentProfile.builder()
                    .user(user)
                    .university(req.getUniversity())
                    .degreeLevel(req.getDegreeLevel())
                    .phone(req.getPhone())
                    .build());
        } else if (req.getRole() == Role.RECRUITER) {
            CompanyProfile company = companyRepo.save(CompanyProfile.builder()
                    .user(user)
                    .companyName(req.getCompanyName() != null ? req.getCompanyName() : "Entreprise " + req.getFullName())
                    .sector(req.getSector())
                    .city(req.getCity())
                    .website(req.getWebsite())
                    .build());
            companyId = company.getId();
        }

        String token = jwtService.generateToken(user, companyId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(token, user.getId(), user.getEmail(), user.getFullName(), user.getRole().name(), companyId));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }

        Long companyId = null;
        if (user.getRole() == Role.RECRUITER) {
            companyId = companyRepo.findByUserId(user.getId()).map(CompanyProfile::getId).orElse(null);
        }

        String token = jwtService.generateToken(user, companyId);
        return ResponseEntity.ok(new AuthResponse(token, user.getId(), user.getEmail(), user.getFullName(), user.getRole().name(), companyId));
    }
}
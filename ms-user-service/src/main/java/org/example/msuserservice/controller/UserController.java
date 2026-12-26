package org.example.msuserservice.controller;

import lombok.RequiredArgsConstructor;
import org.example.msuserservice.entity.*;
import org.example.msuserservice.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;
    private final CompanyProfileRepository companyRepository;

    @GetMapping("/users/{id}")
    public ResponseEntity<?> getUserById(@PathVariable Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        return ResponseEntity.ok(Map.of(
                "id", user.getId(),
                "email", user.getEmail(),
                "fullName", user.getFullName(),
                "role", user.getRole().name()
        ));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id,
                                        @RequestHeader(value = "X-User-Id", required = false) Long requesterId,
                                        @RequestBody Map<String, String> updates) {
        if (requesterId != null && !requesterId.equals(id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à une ressource tierce");
        }
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (updates.containsKey("fullName")) {
            user.setFullName(updates.get("fullName"));
        }
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("id", user.getId(), "fullName", user.getFullName(), "email", user.getEmail()));
    }

    @GetMapping("/companies/{id}")
    public ResponseEntity<CompanyProfile> getCompanyById(@PathVariable Long id) {
        CompanyProfile company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entreprise introuvable"));
        return ResponseEntity.ok(company);
    }
}
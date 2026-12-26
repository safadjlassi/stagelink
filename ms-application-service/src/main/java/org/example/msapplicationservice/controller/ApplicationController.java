package org.example.msapplicationservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.msapplicationservice.dto.ApplicationRequest;
import org.example.msapplicationservice.entity.Application;
import org.example.msapplicationservice.repository.ApplicationRepository;
import org.example.msapplicationservice.service.ApplicationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationRepository applicationRepository;
    private final ApplicationService applicationService;

    @PostMapping
    public ResponseEntity<Application> submitApplication(
            @Valid @RequestBody ApplicationRequest req,
            @RequestHeader(value = "X-Role", defaultValue = "STUDENT") String role,
            @RequestHeader("X-User-Id") Long studentId) {
        if (!"STUDENT".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Rôle STUDENT requis");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.apply(req, studentId));
    }

    @GetMapping("/me")
    public ResponseEntity<List<Application>> getMyApplications(@RequestHeader("X-User-Id") Long studentId) {
        return ResponseEntity.ok(applicationRepository.findByStudentId(studentId));
    }

    @GetMapping("/offer/{offerId}")
    public ResponseEntity<List<Application>> getApplicationsByOffer(@PathVariable Long offerId) {
        return ResponseEntity.ok(applicationRepository.findByOfferId(offerId));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Application> updateApplicationStatus(
            @PathVariable Long id,
            @RequestHeader(value = "X-Role", defaultValue = "RECRUITER") String role,
            @RequestBody Map<String, String> body) {
        if (!"RECRUITER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Rôle RECRUITER requis");
        }
        return ResponseEntity.ok(applicationService.updateStatus(id, body.get("status")));
    }
}
package org.example.msofferservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.msofferservice.dto.OfferRequest;
import org.example.msofferservice.entity.Offer;
import org.example.msofferservice.entity.OfferStatus;
import org.example.msofferservice.repository.OfferRepository;
import org.example.msofferservice.service.OfferService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/offers")
@RequiredArgsConstructor
public class OfferController {

    private final OfferRepository offerRepository;
    private final OfferService offerService;

    @PostMapping
    public ResponseEntity<Offer> createOffer(
            @Valid @RequestBody OfferRequest req,
            @RequestHeader(value = "X-Role", defaultValue = "RECRUITER") String role,
            @RequestHeader("X-User-Id") Long recruiterId,
            @RequestHeader("X-Company-Id") Long companyId) {
        if (!"RECRUITER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Rôle RECRUITER requis");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(offerService.createOffer(req, recruiterId, companyId));
    }

    @GetMapping
    public ResponseEntity<List<Offer>> searchOffers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) OfferStatus status) {
        List<Offer> offers = offerRepository.findAll().stream()
                .filter(o -> status == null || o.getStatus() == status)
                .filter(o -> type == null || (o.getType() != null && o.getType().equalsIgnoreCase(type)))
                .filter(o -> location == null || (o.getLocation() != null && o.getLocation().toLowerCase().contains(location.toLowerCase())))
                .filter(o -> keyword == null || o.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .toList();
        return ResponseEntity.ok(offers);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Offer> getOfferById(@PathVariable Long id) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        return ResponseEntity.ok(offer);
    }

    @GetMapping("/{id}/availability")
    public ResponseEntity<?> checkAvailability(@PathVariable Long id) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        return ResponseEntity.ok(Map.of(
                "offerId", offer.getId(),
                "status", offer.getStatus().name(),
                "available", offer.getStatus() == OfferStatus.OPEN
        ));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Offer> updateStatus(
            @PathVariable Long id,
            @RequestHeader("X-Company-Id") Long companyId,
            @RequestBody Map<String, String> body) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable"));
        if (!offer.getCompanyId().equals(companyId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé : cette offre appartient à une autre entreprise");
        }
        OfferStatus newStatus = OfferStatus.valueOf(body.get("status").toUpperCase());
        offer.setStatus(newStatus);
        return ResponseEntity.ok(offerRepository.save(offer));
    }
}
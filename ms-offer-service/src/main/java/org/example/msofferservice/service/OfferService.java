package org.example.msofferservice.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import org.example.msofferservice.client.UserClient;
import org.example.msofferservice.dto.OfferRequest;
import org.example.msofferservice.entity.Offer;
import org.example.msofferservice.entity.OfferStatus;
import org.example.msofferservice.repository.OfferRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class OfferService {

    private final OfferRepository offerRepository;
    private final UserClient userClient;

    @CircuitBreaker(name = "userServiceCB", fallbackMethod = "verifyCompanyFallback")
    public void verifyCompanyExists(Long companyId) {
        try {
            userClient.getCompanyById(companyId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Entreprise introuvable");
        }
    }

    public void verifyCompanyFallback(Long companyId, Throwable t) {
        if (t instanceof ResponseStatusException rse) {
            throw rse;
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Vérification de l'entreprise impossible");
    }

    public Offer createOffer(OfferRequest req, Long recruiterId, Long companyId) {
        if (companyId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Identifiant entreprise manquant");
        }
        verifyCompanyExists(companyId);

        Offer offer = Offer.builder()
                .title(req.getTitle())
                .description(req.getDescription())
                .type(req.getType())
                .location(req.getLocation())
                .durationMonths(req.getDurationMonths())
                .requiredSkills(req.getRequiredSkills())
                .recruiterId(recruiterId)
                .companyId(companyId)
                .status(OfferStatus.OPEN)
                .build();

        return offerRepository.save(offer);
    }
}
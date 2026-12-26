package org.example.msapplicationservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.msapplicationservice.client.OfferClient;
import org.example.msapplicationservice.dto.ApplicationRequest;
import org.example.msapplicationservice.dto.OfferAvailabilityDto;
import org.example.msapplicationservice.entity.Application;
import org.example.msapplicationservice.entity.ApplicationStatus;
import org.example.msapplicationservice.event.ApplicationSubmittedEvent;
import org.example.msapplicationservice.repository.ApplicationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final OfferClient offerClient;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @CircuitBreaker(name = "offerServiceCB", fallbackMethod = "checkOfferFallback")
    public OfferAvailabilityDto verifyOfferOpen(Long offerId) {
        try {
            return offerClient.checkAvailability(offerId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable");
        }
    }

    public OfferAvailabilityDto checkOfferFallback(Long offerId, Throwable t) {
        if (t instanceof ResponseStatusException rse) {
            throw rse;
        }
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service des offres indisponible");
    }

    public Application apply(ApplicationRequest req, Long studentId) {
        if (applicationRepository.existsByStudentIdAndOfferId(studentId, req.getOfferId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous avez déjà postulé à cette offre");
        }

        OfferAvailabilityDto availability = verifyOfferOpen(req.getOfferId());
        if (availability == null || !availability.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cette offre est fermée aux candidatures");
        }

        Application application = Application.builder()
                .studentId(studentId)
                .offerId(req.getOfferId())
                .coverLetter(req.getCoverLetter())
                .status(ApplicationStatus.PENDING)
                .build();

        Application saved = applicationRepository.save(application);

        // Publication asynchrone sur Kafka (candidature soumise)
        try {
            ApplicationSubmittedEvent event = ApplicationSubmittedEvent.builder()
                    .applicationId(saved.getId())
                    .studentId(saved.getStudentId())
                    .offerId(saved.getOfferId())
                    .status(saved.getStatus().name())
                    .build();
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("application-submitted", String.valueOf(saved.getId()), payload);
            log.info("Événement Kafka publié sur application-submitted : {}", payload);
        } catch (Exception e) {
            log.error("Erreur lors de la publication Kafka : {}", e.getMessage());
        }

        return saved;
    }

    public Application updateStatus(Long id, String statusStr) {
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidature introuvable"));

        ApplicationStatus newStatus;
        try {
            newStatus = ApplicationStatus.valueOf(statusStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statut invalide (ACCEPTED ou REJECTED attendu)");
        }

        app.setStatus(newStatus);
        Application saved = applicationRepository.save(app);

        // Publication asynchrone sur Kafka (décision du recruteur)
        try {
            Map<String, Object> event = Map.of(
                    "applicationId", saved.getId(),
                    "studentId", saved.getStudentId(),
                    "offerId", saved.getOfferId(),
                    "status", saved.getStatus().name()
            );
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("application-status-updated", String.valueOf(saved.getId()), payload);
            log.info("Événement Kafka publié sur application-status-updated : {}", payload);
        } catch (Exception e) {
            log.error("Erreur lors de la publication Kafka (status-updated) : {}", e.getMessage());
        }

        return saved;
    }
}
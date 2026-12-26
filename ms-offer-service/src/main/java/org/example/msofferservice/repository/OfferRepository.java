package org.example.msofferservice.repository;

import org.example.msofferservice.entity.Offer;
import org.example.msofferservice.entity.OfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    List<Offer> findByStatus(OfferStatus status);
    List<Offer> findByCompanyId(Long companyId);
}
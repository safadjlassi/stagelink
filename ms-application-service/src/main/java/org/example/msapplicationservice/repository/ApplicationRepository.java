package org.example.msapplicationservice.repository;

import org.example.msapplicationservice.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    boolean existsByStudentIdAndOfferId(Long studentId, Long offerId);
    List<Application> findByStudentId(Long studentId);
    List<Application> findByOfferId(Long offerId);
}
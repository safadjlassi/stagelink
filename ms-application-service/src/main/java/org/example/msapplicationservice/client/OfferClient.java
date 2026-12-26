package org.example.msapplicationservice.client;

import org.example.msapplicationservice.dto.OfferAvailabilityDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "ms-offer-service")
public interface OfferClient {

    @GetMapping("/offers/{id}/availability")
    OfferAvailabilityDto checkAvailability(@PathVariable("id") Long id);
}
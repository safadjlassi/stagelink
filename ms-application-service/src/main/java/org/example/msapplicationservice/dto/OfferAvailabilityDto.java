package org.example.msapplicationservice.dto;

import lombok.Data;

@Data
public class OfferAvailabilityDto {
    private Long offerId;
    private String status;
    private boolean available;
}
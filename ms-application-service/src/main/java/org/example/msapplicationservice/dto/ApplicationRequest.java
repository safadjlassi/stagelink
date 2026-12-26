package org.example.msapplicationservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ApplicationRequest {
    @NotNull
    private Long offerId;
    private String coverLetter;
}
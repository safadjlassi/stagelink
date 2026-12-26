package org.example.msofferservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.List;

@Data
public class OfferRequest {
    @NotBlank
    private String title;
    private String description;
    private String type; // STAGE ou PFE
    private String location;
    private Integer durationMonths;
    private List<String> requiredSkills;
}
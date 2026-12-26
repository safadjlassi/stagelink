package org.example.msapplicationservice.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSubmittedEvent {
    private Long applicationId;
    private Long studentId;
    private Long offerId;
    private String status;
}
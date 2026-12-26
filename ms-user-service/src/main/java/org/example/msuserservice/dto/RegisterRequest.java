package org.example.msuserservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.example.msuserservice.entity.Role;

@Data
public class RegisterRequest {
    @Email
    @NotBlank
    private String email;

    @NotBlank
    private String password;

    @NotBlank
    private String fullName;

    @NotNull
    private Role role; // STUDENT ou RECRUITER

    // Champs Étudiant
    private String university;
    private String degreeLevel;
    private String phone;

    // Champs Recruteur / Entreprise
    private String companyName;
    private String sector;
    private String city;
    private String website;
}
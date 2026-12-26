package org.example.msuserservice.config;

import lombok.RequiredArgsConstructor;
import org.example.msuserservice.entity.Role;
import org.example.msuserservice.entity.User;
import org.example.msuserservice.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (!userRepository.existsByEmail("admin@stagelink.tn")) {
            userRepository.save(User.builder()
                    .email("admin@stagelink.tn")
                    .password(passwordEncoder.encode("Admin123!"))
                    .fullName("Administrateur StageLink")
                    .role(Role.ADMIN)
                    .build());
            System.out.println(">>> Compte ADMIN créé : admin@stagelink.tn / Admin123!");
        }
    }
}
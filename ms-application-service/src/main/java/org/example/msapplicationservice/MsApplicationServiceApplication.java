package org.example.msapplicationservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class MsApplicationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MsApplicationServiceApplication.class, args);
    }
}
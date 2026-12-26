package org.example.msofferservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class MsOfferServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MsOfferServiceApplication.class, args);
    }
}
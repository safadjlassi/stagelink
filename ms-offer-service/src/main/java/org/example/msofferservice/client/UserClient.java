package org.example.msofferservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.Map;

@FeignClient(name = "ms-user-service")
public interface UserClient {

    @GetMapping("/companies/{id}")
    Map<String, Object> getCompanyById(@PathVariable("id") Long id);
}
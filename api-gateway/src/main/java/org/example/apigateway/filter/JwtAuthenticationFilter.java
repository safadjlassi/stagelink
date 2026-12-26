package org.example.apigateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        // 1. Routes publiques (inscription, connexion, consultation publique des offres, santé)
        if (isPublicRoute(path, method)) {
            return chain.filter(exchange);
        }

        // 2. Vérifier la présence du header Authorization: Bearer <token>
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        try {
            SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Object userId = claims.get("userId");
            Object role = claims.get("role");
            Object companyId = claims.get("companyId");

            // 3. Nettoyer tout header X-* forgé par le client et injecter les valeurs certifiées du JWT
            ServerHttpRequest.Builder mutatedBuilder = request.mutate()
                    .headers(headers -> {
                        headers.remove("X-User-Id");
                        headers.remove("X-Role");
                        headers.remove("X-Company-Id");
                        if (userId != null) headers.add("X-User-Id", String.valueOf(userId));
                        if (role != null) headers.add("X-Role", String.valueOf(role));
                        if (companyId != null) headers.add("X-Company-Id", String.valueOf(companyId));
                    });

            return chain.filter(exchange.mutate().request(mutatedBuilder.build()).build());

        } catch (Exception e) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    private boolean isPublicRoute(String path, HttpMethod method) {
        if (method == HttpMethod.OPTIONS) return true;
        if (path.startsWith("/auth/")) return true;
        if (path.equals("/users") && method == HttpMethod.POST) return true;
        if (path.startsWith("/offers") && method == HttpMethod.GET) return true;
        return false;
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
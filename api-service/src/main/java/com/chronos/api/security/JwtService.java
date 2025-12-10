package com.chronos.api.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private final Algorithm algorithm;
    private final long expirationSeconds;

    public JwtService(
            @Value("${security.jwt.secret:changeme-secret-key}") String secret,
            @Value("${security.jwt.expiration-seconds:3600}") long expirationSeconds) {
        this.algorithm = Algorithm.HMAC256(secret);
        this.expirationSeconds = expirationSeconds;
    }

    public String generateToken(UserDetails userDetails) {
        Instant now = Instant.now();
        return JWT.create()
                .withSubject(userDetails.getUsername())
                .withClaim("roles", userDetails.getAuthorities().stream().map(a -> a.getAuthority()).toList())
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(now.plusSeconds(expirationSeconds)))
                .sign(algorithm);
    }

    public String extractUsername(String token) {
        return decode(token).getSubject();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        DecodedJWT jwt = decode(token);
        return jwt.getSubject().equals(userDetails.getUsername())
                && jwt.getExpiresAt().after(new Date());
    }

    private DecodedJWT decode(String token) {
        return JWT.require(algorithm).build().verify(token);
    }
}

package com.antlantconsult.immobilisation_backend.security;

import com.antlantconsult.immobilisation_backend.config.JwtConfig;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Utilitaire JWT — utilise l'API JJWT 0.12.x (non dépréciée).
 * Méthodes remplacées :
 *   Jwts.parserBuilder()  →  Jwts.parser()
 *   .parseClaimsJws()     →  .parseSignedClaims()
 *   SignatureAlgorithm    →  clé HMAC déduite automatiquement par Keys.hmacShaKeyFor()
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtUtil {

    private final JwtConfig jwtConfig;
    private SecretKey cachedKey;

    private SecretKey getSigningKey() {
        if (cachedKey == null) {
            cachedKey = Keys.hmacShaKeyFor(jwtConfig.getSecret().getBytes(StandardCharsets.UTF_8));
        }
        return cachedKey;
    }

    /** Génère un token à partir d'un objet Authentication Spring Security. */
    public String generateToken(Authentication authentication) {
        return buildToken(authentication.getName());
    }

    /** Génère un token directement depuis un username. */
    public String generateTokenFromUsername(String username) {
        return buildToken(username);
    }

    private String buildToken(String username) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtConfig.getExpirationMs());
        return Jwts.builder()
                .subject(username)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey())   // algorithme déduit de la clé (HS256/384/512)
                .compact();
    }

    /** Extrait le username (subject) du token. */
    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public String getUsernameFromToken(String token) {
        return extractUsername(token);
    }

    /** Valide le token (signature + expiration). */
    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (io.jsonwebtoken.security.SignatureException e) {
            log.error("Signature JWT invalide: {}", e.getMessage());
        } catch (io.jsonwebtoken.MalformedJwtException e) {
            log.error("Token JWT malformé: {}", e.getMessage());
        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            log.error("Token JWT expiré: {}", e.getMessage());
        } catch (io.jsonwebtoken.UnsupportedJwtException e) {
            log.error("Token JWT non supporté: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.error("Claims JWT vides: {}", e.getMessage());
        }
        return false;
    }

    public long getExpirationTime() {
        return jwtConfig.getExpirationMs();
    }

    // ── API JJWT 0.12 : parser() + verifyWith() + parseSignedClaims() ─────────
    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}

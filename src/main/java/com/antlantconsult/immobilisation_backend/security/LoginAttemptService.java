package com.antlantconsult.immobilisation_backend.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rate limiting en mémoire pour /api/v1/auth/login.
 *
 * Règle : 5 échecs dans une fenêtre de 5 minutes => blocage 15 minutes.
 * La clé combine l'email et l'IP pour éviter qu'un attaquant bloque
 * le compte d'une victime (verrouillage ciblé par email seul = DoS).
 *
 * Limites assumées : compteur en mémoire (mono-instance, remis à zéro
 * au redémarrage). Pour du multi-instance, brancher un store partagé
 * (Redis) — le point d'extension est ce composant.
 */
@Component
@Slf4j
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(5);
    private static final Duration LOCKOUT = Duration.ofMinutes(15);
    private static final int MAX_ENTRIES = 10_000;

    private record Attempt(int failures, Instant firstFailure, Instant lockedUntil) {}

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    /** Lève 429 si la clé est actuellement bloquée. */
    public void assertAllowed(String key) {
        purgeIfNeeded();
        Attempt a = attempts.get(key);
        if (a != null && a.lockedUntil() != null && a.lockedUntil().isAfter(Instant.now())) {
            log.warn("Login bloqué (rate limit) pour clé: {}", maskKey(key));
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Trop de tentatives de connexion. Réessayez dans quelques minutes.");
        }
    }

    public void onSuccess(String key) {
        attempts.remove(key);
    }

    public void onFailure(String key) {
        Instant now = Instant.now();
        attempts.compute(key, (k, a) -> {
            // Fenêtre expirée ou verrou expiré : on repart d'un compteur neuf
            // si le verrou est passé, sinon on continue à compter.
            if (a == null) {
                return new Attempt(1, now, null);
            }
            if (a.lockedUntil() != null && a.lockedUntil().isAfter(now)) {
                return a; // déjà bloqué : on ne prolonge pas à chaque essai
            }
            if (a.firstFailure().plus(WINDOW).isBefore(now)) {
                return new Attempt(1, now, null);
            }
            int failures = a.failures() + 1;
            Instant lockedUntil = failures >= MAX_ATTEMPTS ? now.plus(LOCKOUT) : null;
            if (lockedUntil != null) {
                log.warn("Verrouillage login 15 min pour clé: {} ({} échecs)", maskKey(key), failures);
            }
            return new Attempt(failures, a.firstFailure(), lockedUntil);
        });
    }

    private void purgeIfNeeded() {
        if (attempts.size() <= MAX_ENTRIES) {
            return;
        }
        Instant now = Instant.now();
        attempts.entrySet().removeIf(e -> {
            Attempt a = e.getValue();
            Instant expiry = a.firstFailure().plus(WINDOW).plus(LOCKOUT);
            return expiry.isBefore(now);
        });
    }

    /** Ne jamais journaliser l'email en clair dans les logs de sécurité. */
    private String maskKey(String key) {
        int sep = key.indexOf('|');
        String id = sep > 0 ? key.substring(0, sep) : key;
        return id.length() <= 2 ? "***" : id.charAt(0) + "***" + id.charAt(id.length() - 1);
    }
}

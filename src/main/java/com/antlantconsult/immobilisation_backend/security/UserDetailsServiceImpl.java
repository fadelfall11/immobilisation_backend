package com.antlantconsult.immobilisation_backend.security;

import com.antlantconsult.immobilisation_backend.entity.Utilisateur;
import com.antlantconsult.immobilisation_backend.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Locale;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    /** Cache court, invalidé immédiatement lors des changements de compte. */
    private static final long CACHE_TTL_MS = 5_000;

    private record CachedUserDetails(UserDetails details, Instant expiresAt) {}

    private final UtilisateurRepository utilisateurRepository;
    private final Map<String, CachedUserDetails> cache = new ConcurrentHashMap<>();

    public void invalidate(String email) {
        if (email != null) {
            cache.remove(email.toLowerCase(Locale.ROOT));
        }
    }

    public void invalidateAfterCommit(String email) {
        if (email == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidate(email);
                }
            });
        } else {
            invalidate(email);
        }
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String cacheKey = email.toLowerCase(Locale.ROOT);
        CachedUserDetails cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return cached.details();
        }

        Utilisateur utilisateur = utilisateurRepository.findByEmailAndActifTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur non trouvé avec email: " + email));

        String role = utilisateur.getRole();
        if (!role.startsWith("ROLE_")) {
            role = "ROLE_" + role;
        }

        UserDetails details = new UserPrincipal(
                utilisateur.getId(),
                utilisateur.getEmail(),
                utilisateur.getMotPasse(),
                Collections.singletonList(new SimpleGrantedAuthority(role)),
                utilisateur.getActif()
        );
        cache.put(cacheKey, new CachedUserDetails(details, Instant.now().plusMillis(CACHE_TTL_MS)));
        return details;
    }
}

package com.antlantconsult.immobilisation_backend.service;

import com.antlantconsult.immobilisation_backend.dto.AuthRequest;
import com.antlantconsult.immobilisation_backend.dto.AuthResponse;

public interface AuthService {
    AuthResponse login(AuthRequest request);
}

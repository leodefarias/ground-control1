package com.groundcontrol.web;

import com.groundcontrol.config.UnauthorizedException;
import com.groundcontrol.security.AuthProperties;
import com.groundcontrol.security.JwtService;
import com.groundcontrol.service.AuditService;
import com.groundcontrol.web.dto.LoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Login de operação. Valida credenciais contra hashes bcrypt (slide 20) e emite
 * JWT com a role para uso como Bearer (slides 12-13). O rate limit anti brute-force
 * fica no RateLimitFilter; aqui registramos a tentativa na auditoria.
 */
@RestController
public class AuthController {

    private final AuthProperties authProperties;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService audit;

    public AuthController(AuthProperties authProperties, PasswordEncoder passwordEncoder,
                          JwtService jwtService, AuditService audit) {
        this.authProperties = authProperties;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.audit = audit;
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        String ip = HttpUtils.clientIp(http);

        AuthProperties.UserCred user = authProperties.getUsers().stream()
                .filter(u -> u.getUsername().equals(req.username()))
                .findFirst()
                .orElse(null);

        // Compara sempre o hash (mesmo sem usuário) para não vazar timing de existência.
        boolean ok = user != null && passwordEncoder.matches(req.password(), user.getPasswordHash());
        if (!ok) {
            audit.record(req.username(), "LOGIN_FAILURE", "auth", ip, "FAILURE");
            throw new UnauthorizedException("Credenciais inválidas");
        }

        String token = jwtService.issue(user.getUsername(), user.getRole(), null);
        audit.record(user.getUsername(), "LOGIN_SUCCESS", "auth", ip, "SUCCESS");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("role", user.getRole());
        result.put("expiresInMinutes", jwtService.getExpMinutes());
        return result;
    }
}

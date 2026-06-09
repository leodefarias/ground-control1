package com.groundcontrol.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Idempotency Keys (slide 17): garante que reenvios com a mesma chave (clique-duplo,
 * retry de rede) não criem recursos duplicados. Guarda a 1ª resposta por uma janela
 * curta em cache em memória (Caffeine). Escopo por chave composta cliente+rota.
 */
@Service
public class IdempotencyService {

    private final Cache<String, Object> cache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(10))
            .maximumSize(10_000)
            .build();

    public Optional<Object> get(String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        return Optional.ofNullable(cache.getIfPresent(key));
    }

    public void put(String key, Object response) {
        if (key == null || key.isBlank()) return;
        cache.put(key, response);
    }
}

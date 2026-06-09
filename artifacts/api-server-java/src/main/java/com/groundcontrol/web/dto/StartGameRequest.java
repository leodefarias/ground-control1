package com.groundcontrol.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Entrada de /game/start. Valida tipagem, presença e tamanho (slide 6) e restringe
 * o conjunto de caracteres por allowlist — bloqueia {@code <script>} (XSS) e
 * flooding/buffer overflow por tamanho excessivo (slides 7, 9).
 */
public record StartGameRequest(
        @NotBlank(message = "player_name é obrigatório")
        @Size(max = 50, message = "player_name excede 50 caracteres")
        @Pattern(regexp = "[\\p{L}0-9 ._-]+", message = "player_name contém caracteres inválidos")
        @JsonProperty("player_name") String playerName
) {}

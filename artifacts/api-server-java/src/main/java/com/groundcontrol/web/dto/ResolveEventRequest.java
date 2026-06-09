package com.groundcontrol.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Size;

/** Entrada (opcional) de /events/{eventId}/resolve. */
public record ResolveEventRequest(
        @Size(max = 100)
        @JsonProperty("resolved_by") String resolvedBy
) {}

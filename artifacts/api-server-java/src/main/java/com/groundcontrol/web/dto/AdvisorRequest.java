package com.groundcontrol.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Entrada de /advisor. */
public record AdvisorRequest(
        @NotBlank @Size(max = 36)
        @JsonProperty("mission_id") String missionId
) {}

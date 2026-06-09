package com.groundcontrol.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Entrada de /orders/send. {@code order_type} é revalidado contra o enum
 * GameConstants.ORDER_TYPES no controller (slide 8). IDs seguem formato controlado.
 */
public record SendOrderRequest(
        @NotBlank @Size(max = 36)
        @JsonProperty("mission_id") String missionId,

        @NotBlank @Size(max = 100)
        @JsonProperty("order_type") String orderType,

        @Size(max = 50)
        @JsonProperty("target_crew_id") String targetCrewId,

        @Size(max = 36)
        @JsonProperty("checklist_id") String checklistId,

        @Size(max = 36)
        @JsonProperty("event_id") String eventId
) {}

package com.groundcontrol.constants;

public record EventDefinition(
        String id,
        String name,
        String severity,
        String description
) {}

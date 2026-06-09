package com.groundcontrol.constants;

public record ResourceDefinition(
        String key,
        double initialValue,
        double maxValue,
        double consumptionPerTurn
) {}

package com.groundcontrol.constants;

public record PhaseDef(
        int phase,
        String name,
        int startDay,
        int endDay,
        double startDistanceKm,
        double endDistanceKm,
        int commDelay,
        double psychModifier
) {}

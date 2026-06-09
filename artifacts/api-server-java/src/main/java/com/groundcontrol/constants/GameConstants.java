package com.groundcontrol.constants;

import java.util.List;

public final class GameConstants {

    private GameConstants() {}

    // -------------------------------------------------------------------------
    // Crew roster
    // -------------------------------------------------------------------------

    public static final List<CrewDefinition> CREW = List.of(
            new CrewDefinition("cmd", "Cmdr. Sarah Chen", "Commander", "👩‍🚀", "stoic, decisive, carries the weight of the mission"),
            new CrewDefinition("plt", "Lt. Marcus Webb",  "Pilot",     "🧑‍✈️",  "optimistic, technical, misses his family"),
            new CrewDefinition("med", "Dr. Amara Osei",   "Medical Officer", "👩‍⚕️", "empathetic, observant, worries about crew morale"),
            new CrewDefinition("eng", "Dr. Yuri Petrov",  "Engineer",  "🧑‍🔧", "pragmatic, blunt, solves problems under pressure"),
            new CrewDefinition("sci", "Dr. Lena Park",    "Scientist", "👩‍🔬", "curious, hopeful, finds meaning in the mission"),
            new CrewDefinition("geo", "Dr. James Okafor", "Geologist", "🧑‍🔬", "philosophical, reflective, increasingly introspective")
    );

    // -------------------------------------------------------------------------
    // Resources
    // -------------------------------------------------------------------------

    public static final List<ResourceDefinition> RESOURCES = List.of(
            new ResourceDefinition("oxygen",      100, 100, 0.8),
            new ResourceDefinition("food",        100, 100, 0.5),
            new ResourceDefinition("water",       100, 100, 0.6),
            new ResourceDefinition("fuel",        100, 100, 0.2),
            new ResourceDefinition("power",       100, 100, 1.0),
            new ResourceDefinition("medkits",      20,  20, 0.0),
            new ResourceDefinition("spare_parts",  15,  15, 0.0)
    );

    // -------------------------------------------------------------------------
    // Order types
    // -------------------------------------------------------------------------

    public static final List<OrderDefinition> ORDER_TYPES = List.of(
            new OrderDefinition("ration",          "Racionamento de Emergência",       1),
            new OrderDefinition("repair",          "Reparar Equipamento",                   3),
            new OrderDefinition("rest",            "Descanso da Tripulação",      4),
            new OrderDefinition("exercise",        "Exercício Físico",            2),
            new OrderDefinition("med_check",       "Avaliação Médica",       2),
            new OrderDefinition("power_save",      "Economia de Energia",                   1),
            new OrderDefinition("boost_morale",    "Atividade de Moral",                    2),
            new OrderDefinition("nav_correct",     "Correção de Trajetória", 1),
            new OrderDefinition("science",         "Experimento Científico",           5),
            new OrderDefinition("emergency",       "Protocolo de Emergência",          1),
            new OrderDefinition("diag_solar",      "Diagnóstico Solar",               2),
            new OrderDefinition("med_eval",        "Avaliação Médica Detalhada", 2),
            new OrderDefinition("nav_burn",        "Manobra de Propulsão",             1),
            new OrderDefinition("life_supp",       "Manutenção do Suporte de Vida", 3),
            new OrderDefinition("science_exp",     "Expedição Científica",   4),
            new OrderDefinition("inventory_check", "Inventário de Suprimentos",        3)
    );

    // -------------------------------------------------------------------------
    // Mission phases
    // -------------------------------------------------------------------------

    public static final List<PhaseDef> PHASES = List.of(
            new PhaseDef(1, "Partida da Terra",              1,   30,  0,            10_000_000,  1, 1.0),
            new PhaseDef(2, "Trânsito no Espaço Profundo", 31, 180, 10_000_000, 200_000_000, 2, 1.5),
            new PhaseDef(3, "Aproximação de Marte", 181, 250, 200_000_000, 55_000_000,  3, 2.0),
            new PhaseDef(4, "Órbita de Marte",           251, 9999, 55_000_000, 55_000_000,  3, 2.5)
    );

    // -------------------------------------------------------------------------
    // Events
    // -------------------------------------------------------------------------

    public static final List<EventDefinition> EVENTS = List.of(
            new EventDefinition("solar_storm",    "Tempestade Solar",              "blackout",  "Erupção solar severa interrompeu todas as comunicações"),
            new EventDefinition("equipment_fail", "Falha de Equipamento",          "high",      "Sistema crítico apresentou falha técnica"),
            new EventDefinition("medical",        "Emergência Médica",   "high",      "Tripulante necessita atenção médica urgente"),
            new EventDefinition("meteor_shower",  "Chuva de Meteoros",             "medium",    "Impactos menores detectados no casco"),
            new EventDefinition("psych_crisis",   "Crise Psicológica",        "medium",    "Tripulação apresenta sinais de estresse severo"),
            new EventDefinition("psych_drift",    "Deriva Psicológica",       "high",      "Tripulante apresenta comportamento errático"),
            new EventDefinition("nav_error",      "Erro de Navegação",   "high",      "Desvio detectado na trajetória calculada"),
            new EventDefinition("oxygen_leak",    "Vazamento de Oxigênio",    "critical",  "Perda gradual de oxigênio detectada no módulo"),
            new EventDefinition("hull_breach",    "Brecha no Casco",               "critical",  "Micro-fratura detectada no casco da nave"),
            new EventDefinition("good_news",      "Boas Notícias da Terra",   "positive",  "Mensagem positiva recebida da Terra"),
            new EventDefinition("earth_message",  "Mensagem da Terra",             "positive",  "Comunicado especial recebido do Controle de Missão"),
            new EventDefinition("power_surge",    "Sobretensão Elétrica","medium",    "Flutuação de energia detectada nos sistemas")
    );

    // -------------------------------------------------------------------------
    // Scalar constants
    // -------------------------------------------------------------------------

    public static final int    MARS_ARRIVAL_SOL            = 251;
    public static final double SPEED_OF_LIGHT_KM_S         = 299792.458;
    public static final int    NORMAL_TICK_MS               = 24000;
    public static final int    BLACKOUT_TICK_MS             = 15000;
    public static final double EVENT_TRIGGER_CHANCE         = 0.22;
    public static final double CREW_MSG_CHANCE_WITH_EVENTS  = 0.30;
    public static final double CREW_MSG_CHANCE_NO_EVENTS    = 0.10;
    public static final int    MAX_ACTIVE_EVENTS            = 3;
    public static final int    AUTONOMY_TRIGGER_TURNS       = 2;
    public static final int    AUTONOMY_SCORE_PENALTY       = -10;
    public static final int    BLACKOUT_DURATION_TURNS      = 3;

    // -------------------------------------------------------------------------
    // Utility methods
    // -------------------------------------------------------------------------

    /**
     * Calculate distance from Earth in km based on mission day.
     * Mirrors the TypeScript calculateDistance() function exactly.
     */
    public static double calculateDistance(int missionDay) {
        if (missionDay <= 0) return 0;
        if (missionDay <= 30) {
            return (missionDay / 30.0) * 10_000_000;
        } else if (missionDay <= 180) {
            return 10_000_000 + ((missionDay - 30.0) / 150.0) * 190_000_000;
        } else if (missionDay <= 250) {
            return 200_000_000 - ((missionDay - 180.0) / 70.0) * 145_000_000;
        } else {
            return 55_000_000;
        }
    }

    /**
     * Convert distance in km to one-way signal delay in minutes.
     */
    public static double getSignalMinutes(double distanceKm) {
        return distanceKm / SPEED_OF_LIGHT_KM_S / 60.0;
    }

    /**
     * Derive crew health status string from vital stats.
     * Mirrors the TypeScript calculateCrewStatus() function exactly.
     */
    public static String calculateCrewStatus(double health, double morale, double fatigue) {
        if (health <= 0) return "incapacitated";
        if (health < 20) return "critical";
        if (health < 40 || morale < 20 || fatigue > 90) return "critical";
        if (health < 60 || morale < 35 || fatigue > 70) return "at_risk";
        return "nominal";
    }

    /**
     * Look up a crew definition by crewId. Returns null if not found.
     */
    public static CrewDefinition getCrewDef(String crewId) {
        for (CrewDefinition def : CREW) {
            if (def.crewId().equals(crewId)) return def;
        }
        return null;
    }

    /**
     * Look up a phase definition by phase number.
     * Defaults to PHASES.get(0) if not found.
     */
    public static PhaseDef getPhaseDef(int phase) {
        for (PhaseDef def : PHASES) {
            if (def.phase() == phase) return def;
        }
        return PHASES.get(0);
    }

    /**
     * Determine phase number (1–4) from mission day.
     */
    public static int phaseFromDay(int missionDay) {
        if (missionDay <= 30)  return 1;
        if (missionDay <= 180) return 2;
        if (missionDay <= 250) return 3;
        return 4;
    }

    /**
     * Look up an event definition by eventId. Returns null if not found.
     */
    public static EventDefinition getEventDef(String eventId) {
        for (EventDefinition def : EVENTS) {
            if (def.id().equals(eventId)) return def;
        }
        return null;
    }

    /**
     * Look up an order definition by orderId. Returns null if not found.
     */
    public static OrderDefinition getOrderDef(String orderId) {
        for (OrderDefinition def : ORDER_TYPES) {
            if (def.id().equals(orderId)) return def;
        }
        return null;
    }
}

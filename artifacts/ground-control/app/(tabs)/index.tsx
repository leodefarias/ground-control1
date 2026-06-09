import React, { useEffect, useRef, useState } from "react";
import {
  ActivityIndicator,
  Animated,
  Modal,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { router } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { Ionicons, MaterialCommunityIcons } from "@expo/vector-icons";
import { useQueryClient } from "@tanstack/react-query";
import {
  useGetGameState,
  getGetGameStateQueryKey,
  usePauseMission,
  useResumeMission,
} from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import { useSounds } from "@/hooks/useSounds";
import { useSoundContext } from "@/context/SoundContext";
import { EVENT_ORDER_TYPES, EVENT_ORDER_LABELS } from "@/constants/events";
import { formatMissionElapsed } from "@/utils/formatTime";
import { ResourceGauge } from "@/components/ResourceGauge";
import { BlackoutOverlay } from "@/components/BlackoutOverlay";
import { PauseOverlay } from "@/components/PauseOverlay";
import { MarsPlanet } from "@/components/MarsPlanet";
import { EventAlert } from "@/components/EventAlert";
import { Checklist } from "@/components/Checklist";
import { RESOURCE_LABELS } from "@/constants/events";

const CREW_ICONS: Record<string, keyof typeof MaterialCommunityIcons.glyphMap> = {
  cmd: "shield-account",
  plt: "airplane",
  eng: "wrench",
  sci: "flask",
  med: "medical-bag",
  geo: "earth",
};

const NORMAL_TICK_MS = 24 * 1000;  // must match server (24s = 1 sol)
const BLACKOUT_TICK_MS = 15 * 1000;

export default function MissionScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();
  const queryClient = useQueryClient();
  const { play } = useSounds();
  const { playClick } = useSoundContext();
  const [prevBlackout, setPrevBlackout] = useState(false);
  const prevSol = useRef<number | null>(null);
  const prevUnread = useRef<number>(0);

  // Seconds until backend next auto-ticks (derived from updatedAt)
  const [nextTickSecs, setNextTickSecs] = useState<number | null>(null);
  // Mars arrival ETA string (live, counts down in real time)
  const [marsEta, setMarsEta] = useState<string | null>(null);
  // Live deadline seconds remaining per event { [eventId]: secs }
  const [deadlineSecs, setDeadlineSecs] = useState<Record<string, number>>({});

  const { data: state, isLoading } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      // Poll every 5 s — backend auto-ticks when threshold reached
      refetchInterval: 5_000,
    },
  });

  const invalidateState = () =>
    void queryClient
      .invalidateQueries({ queryKey: getGetGameStateQueryKey(missionId ?? "") })
      .catch(() => {});

  const { mutate: pauseMission, isPending: pausing } = usePauseMission({
    mutation: { onSuccess: invalidateState },
  });
  const { mutate: resumeMission, isPending: resuming } = useResumeMission({
    mutation: { onSuccess: invalidateState },
  });

  const isPaused = state?.mission?.status === "paused";
  const togglePause = () => {
    if (!missionId || pausing || resuming) return;
    playClick();
    if (isPaused) resumeMission({ missionId });
    else pauseMission({ missionId });
  };

  // Detect blackout exit → navigate to comms
  useEffect(() => {
    if (state && prevBlackout && !state.mission.inBlackout) {
      void queryClient.invalidateQueries({ queryKey: getGetGameStateQueryKey(missionId ?? "") }).catch(() => {});
      router.push("/(tabs)/comms");
    }
    if (state) setPrevBlackout(state.mission.inBlackout);
  }, [state?.mission.inBlackout]);

  // Sound: tick advance when sol increments
  useEffect(() => {
    const sol = state?.mission?.currentSol ?? null;
    if (sol !== null && prevSol.current !== null && sol !== prevSol.current) {
      play("tickAdvance");
    }
    prevSol.current = sol;
  }, [state?.mission?.currentSol]);

  // Sound: incoming comms when unread count increases
  useEffect(() => {
    const unread = state?.unreadCommsCount ?? 0;
    if (unread > prevUnread.current) {
      play("commsIncoming");
    }
    prevUnread.current = unread;
  }, [state?.unreadCommsCount]);

  // Game-over redirect is handled globally in app/_layout.tsx (GameOverWatcher)

  const MARS_ARRIVAL_SOL = 251;

  // Live clock + Mars ETA + next-tick + event deadlines, updated every second
  useEffect(() => {
    const tick = () => {
      if (!state?.mission) return;
      const now = Date.now();

      // Paused: backend does not advance, so there is no countdown
      if (state.mission.status === "paused") {
        setNextTickSecs(null);
        return;
      }

      // Next backend tick countdown
      const updatedMs = new Date(state.mission.updatedAt as string | Date).getTime();
      const threshold = state.mission.inBlackout ? BLACKOUT_TICK_MS : NORMAL_TICK_MS;
      const remaining = Math.max(0, threshold - (now - updatedMs));
      setNextTickSecs(Math.ceil(remaining / 1000));

      // Mars arrival ETA — real-time duration countdown
      if (state.mission.phase >= 4) {
        setMarsEta("CHEGOU!");
      } else {
        const daysLeft = Math.max(0, MARS_ARRIVAL_SOL - (state.mission.currentSol ?? 0));
        if (daysLeft <= 0) {
          setMarsEta("CHEGANDO!");
        } else {
          setMarsEta(`${daysLeft} dias restantes`);
        }
      }

      // Per-event deadline countdowns
      const newMap: Record<string, number> = {};
      for (const ev of (state.activeEvents ?? [])) {
        if (ev.deadlineAt) {
          newMap[ev.id] = Math.max(0, Math.ceil((new Date(ev.deadlineAt as string | Date).getTime() - now) / 1000));
        }
      }
      setDeadlineSecs(newMap);
    };
    tick();
    const id = setInterval(tick, 1000);
    return () => clearInterval(id);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state?.mission?.updatedAt, state?.mission?.inBlackout, state?.mission?.status, state?.mission?.currentSol, state?.mission?.phase, state?.activeEvents]);

  const topPad = Platform.OS === "web" ? 67 : insets.top;

  if (!missionId) {
    return (
      <View style={[styles.centered, { backgroundColor: colors.background }]}>
        <Text style={[styles.noMission, { color: colors.mutedForeground }]}>
          Nenhuma missão ativa
        </Text>
        <TouchableOpacity onPress={() => router.replace("/briefing")}>
          <Text style={[styles.startLink, { color: colors.primary }]}>
            Iniciar Nova Missão
          </Text>
        </TouchableOpacity>
      </View>
    );
  }

  if (isLoading) {
    return (
      <View style={[styles.centered, { backgroundColor: colors.background }]}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  const mission = state?.mission;
  const crew = state?.crew ?? [];
  const resources = state?.resources ?? [];
  const events = state?.activeEvents?.filter((e) => e.severity !== "positive") ?? [];
  const checklists = state?.checklists ?? [];
  const unread = state?.unreadCommsCount ?? 0;
  const pendingOrders = state?.pendingOrders ?? [];

  return (
    <View style={[styles.container, { backgroundColor: colors.background }]}>
      {state && (
        <BlackoutOverlay
          visible={state.mission.inBlackout}
          endsAt={state.mission.blackoutEndsAtTurn ?? null}
          currentSol={state.mission.currentSol}
          resources={resources}
          crew={crew}
        />
      )}

      <PauseOverlay visible={!!isPaused} onResume={togglePause} busy={resuming} />

      <ScrollView
        style={{ flex: 1 }}
        contentContainerStyle={[
          styles.scroll,
          { paddingTop: topPad + 8, paddingBottom: 16 },
        ]}
        showsVerticalScrollIndicator={false}
      >
        {mission && (
          <View style={[styles.header, { backgroundColor: colors.card, borderColor: colors.border }]}>
            <View style={styles.headerRow}>
              <View>
                <Text style={[styles.missionName, { color: colors.primary }]}>
                  {mission.missionName}
                </Text>
                <Text style={[styles.phaseName, { color: colors.mutedForeground }]}>
                  {mission.phaseName.toUpperCase()}
                </Text>
              </View>
              <View style={styles.headerRightGroup}>
              <View style={styles.headerRight}>
                <Text style={[styles.turnLabel, { color: colors.accent }]}>
                  {formatMissionElapsed(mission.currentSol, mission.phase)}
                </Text>
                <Text style={[styles.scoreLabel, { color: colors.primary }]}>
                  {mission.score} pts
                </Text>
              </View>
              <TouchableOpacity
                style={[
                  styles.pauseButton,
                  {
                    borderColor: isPaused ? colors.warning : colors.border,
                    backgroundColor: (isPaused ? colors.warning : colors.primary) + "22",
                  },
                ]}
                onPress={togglePause}
                disabled={pausing || resuming}
                activeOpacity={0.8}
              >
                <MaterialCommunityIcons
                  name={isPaused ? "play-circle" : "pause-circle"}
                  size={22}
                  color={isPaused ? colors.warning : colors.primary}
                />
              </TouchableOpacity>
              </View>
            </View>
            <View style={styles.headerMetrics}>
              <View style={styles.metric}>
                <MaterialCommunityIcons name="clock-alert-outline" size={12} color={colors.warning} />
                <Text style={[styles.metricText, { color: colors.warning }]}>
                  ~{mission.commDelay * 15}s DELAY
                </Text>
              </View>
              <View style={styles.metric}>
                <MaterialCommunityIcons name="map-marker-distance" size={12} color={colors.mutedForeground} />
                <Text style={[styles.metricText, { color: colors.mutedForeground }]}>
                  {(mission.distanceKm / 1_000_000).toFixed(1)}M km
                </Text>
              </View>
              <View style={styles.metric}>
                <MaterialCommunityIcons name="layers-triple" size={12} color={colors.mutedForeground} />
                <Text style={[styles.metricText, { color: colors.mutedForeground }]}>
                  FASE {mission.phase}
                </Text>
              </View>
            </View>

            {/* Mars arrival countdown */}
            <View style={[styles.marsEtaRow, {
              backgroundColor: mission.phase >= 4 ? colors.primary + "22" : colors.card,
              borderColor: mission.phase >= 4 ? colors.primary : colors.border,
            }]}>
              <MarsPlanet size={28} arrived={mission.phase >= 4} />
              <Text style={[styles.marsEtaLabel, { color: colors.mutedForeground }]}>
                {mission.phase >= 4 ? "ÓRBITA MARCIANA" : "CHEGADA A MARTE"}
              </Text>
              <Text style={[styles.marsEtaValue, {
                color: mission.phase >= 4 ? colors.primary : colors.accent,
              }]}>
                {marsEta ?? "—"}
              </Text>
            </View>
          </View>
        )}

        {unread > 0 && (
          <TouchableOpacity
            style={[styles.commsBadge, { backgroundColor: colors.accent + "22", borderColor: colors.accent }]}
            onPress={() => { playClick(); router.push("/(tabs)/comms"); }}
          >
            <Ionicons name="chatbubbles" size={14} color={colors.accent} />
            <Text style={[styles.commsBadgeText, { color: colors.accent }]}>
              {unread} MENSAGEM(NS) NÃO LIDA(S)
            </Text>
            <Ionicons name="chevron-forward" size={14} color={colors.accent} />
          </TouchableOpacity>
        )}

        {checklists.length > 0 && (
          <Checklist
            items={checklists}
            orders={pendingOrders}
            onSelectItem={(item) => {
              playClick();
              router.push({
                pathname: "/(tabs)/orders",
                params: { preselect: item.taskId, checklistId: item.id },
              });
            }}
          />
        )}

        {events.map((ev) => (
          <EventAlert
            key={ev.id}
            event={ev}
            secs={deadlineSecs[ev.id]}
            pendingOrders={pendingOrders}
            onRespond={(resolveType, eventId) => {
              playClick();
              router.push({
                pathname: "/(tabs)/orders",
                params: resolveType ? { preselect: resolveType, eventId } : {},
              });
            }}
          />
        ))}

        <Text style={[styles.sectionLabel, { color: colors.mutedForeground }]}>
          RECURSOS DA NAVE
        </Text>
        <View style={styles.resourcesGrid}>
          {resources.map((r) => (
            <ResourceGauge
              key={r.resourceKey}
              label={RESOURCE_LABELS[r.resourceKey] ?? r.resourceKey}
              value={r.currentValue}
              max={r.maxValue}
            />
          ))}
        </View>

        <Text style={[styles.sectionLabel, { color: colors.mutedForeground }]}>
          TRIPULAÇÃO
        </Text>
        <ScrollView horizontal showsHorizontalScrollIndicator={false}>
          <View style={styles.crewRow}>
            {crew.map((c) => {
              const isCritical = c.health < 30 || c.morale < 20;
              const iconName = CREW_ICONS[c.crewId] ?? "account";
              return (
                <TouchableOpacity
                  key={c.crewId}
                  style={[
                    styles.miniCrewCard,
                    {
                      backgroundColor: colors.card,
                      borderColor: isCritical ? colors.destructive : colors.border,
                    },
                  ]}
                  onPress={() => router.push("/(tabs)/crew")}
                >
                  {isCritical && (
                    <View style={[styles.critDot, { backgroundColor: colors.destructive }]} />
                  )}
                  <MaterialCommunityIcons
                    name={iconName}
                    size={22}
                    color={isCritical ? colors.destructive : colors.primary}
                  />
                  <Text style={[styles.crewMiniName, { color: colors.foreground }]}>
                    {c.crewName.split(" ").pop()}
                  </Text>
                  {c.currentTaskId && (
                    <Text style={[styles.crewMiniTask, { color: colors.accent }]}>
                      {c.currentTaskId.toUpperCase()}
                    </Text>
                  )}
                  <View style={[styles.miniBar, { backgroundColor: colors.background }]}>
                    <View
                      style={[
                        styles.miniBarFill,
                        {
                          width: `${c.health}%` as any,
                          backgroundColor: c.health < 30 ? colors.destructive : colors.primary,
                        },
                      ]}
                    />
                  </View>
                  <Text style={[styles.crewMiniStatus, {
                    color: c.status === "nominal" ? colors.primary :
                           c.status === "stressed" ? colors.warning : colors.destructive,
                  }]}>
                    {c.status.toUpperCase()}
                  </Text>
                </TouchableOpacity>
              );
            })}
          </View>
        </ScrollView>
      </ScrollView>

      <View
        style={[
          styles.turnButtonContainer,
          {
            backgroundColor: colors.background,
            borderTopColor: colors.border,
            paddingBottom: Platform.OS === "web" ? 34 : 12,
            marginBottom: Platform.OS === "web" ? 0 : insets.bottom + 58,
          },
        ]}
      >
        {mission?.inBlackout ? (
          <View style={[styles.blackoutBar, { borderColor: colors.destructive + "66" }]}>
            <MaterialCommunityIcons name="weather-lightning" size={14} color={colors.destructive} />
            <Text style={[styles.blackoutBarText, { color: colors.destructive }]}>
              BLACKOUT ATIVO — SINAIS PERDIDOS
            </Text>
          </View>
        ) : (
          <>
            {/* Next sol countdown */}
            <View style={styles.clockRow}>
              <View style={styles.clockLeft}>
                <View style={[styles.pulseDot, { backgroundColor: colors.primary }]} />
                <Text style={[styles.clockLabel, { color: colors.mutedForeground }]}>
                  PRÓX. TICK
                </Text>
              </View>
              <Text style={[styles.clockValue, {
                color: nextTickSecs !== null && nextTickSecs <= 10 ? colors.accent : colors.primary,
              }]}>
                {nextTickSecs !== null
                  ? nextTickSecs > 0 ? `${nextTickSecs}s` : "..."
                  : "—"}
              </Text>
            </View>
          </>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  centered: { flex: 1, alignItems: "center", justifyContent: "center", gap: 16 },
  noMission: { fontFamily: "ShareTechMono_400Regular", fontSize: 14, letterSpacing: 2 },
  startLink: { fontFamily: "Orbitron_700Bold", fontSize: 12, letterSpacing: 2 },
  scroll: { paddingHorizontal: 12, gap: 12 },
  header: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 8,
  },
  headerRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "flex-start",
  },
  missionName: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
  },
  phaseName: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    marginTop: 2,
  },
  headerRightGroup: { flexDirection: "row", alignItems: "center", gap: 10 },
  headerRight: { alignItems: "flex-end" },
  pauseButton: {
    width: 38,
    height: 38,
    borderRadius: 4,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  turnLabel: {
    fontSize: 18,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  scoreLabel: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  headerMetrics: {
    flexDirection: "row",
    gap: 16,
  },
  metric: { flexDirection: "row", alignItems: "center", gap: 4 },
  metricText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  commsBadge: {
    flexDirection: "row",
    alignItems: "center",
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
    gap: 8,
  },
  commsBadgeText: {
    flex: 1,
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  sectionLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
    marginBottom: -4,
  },
  resourcesGrid: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
    justifyContent: "space-between",
  },
  crewRow: { flexDirection: "row", gap: 8, paddingHorizontal: 2 },
  miniCrewCard: {
    width: 70,
    borderWidth: 1,
    borderRadius: 4,
    padding: 8,
    alignItems: "center",
    gap: 4,
    position: "relative",
  },
  critDot: {
    position: "absolute",
    top: 4,
    right: 4,
    width: 6,
    height: 6,
    borderRadius: 3,
  },
  crewMiniName: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    textAlign: "center",
  },
  crewMiniTask: {
    fontSize: 7,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
    textAlign: "center",
    marginTop: -2,
  },
  miniBar: {
    width: "100%",
    height: 3,
    borderRadius: 2,
    overflow: "hidden",
  },
  miniBarFill: { height: "100%", borderRadius: 2 },
  crewMiniStatus: {
    fontSize: 7,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
    textAlign: "center",
  },
  turnButtonContainer: {
    paddingHorizontal: 16,
    paddingTop: 10,
    borderTopWidth: 1,
    gap: 6,
  },
  clockRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  clockLeft: {
    flexDirection: "row",
    alignItems: "center",
    gap: 7,
  },
  pulseDot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  clockLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  clockValue: {
    fontSize: 15,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  nextTickRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
  },
  nextTickLabel: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    flex: 1,
  },
  nextTickValue: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  marsEtaRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 7,
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 6,
    paddingHorizontal: 10,
    marginTop: 4,
  },
  marsEtaLabel: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    flex: 1,
  },
  marsEtaValue: {
    fontSize: 13,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  blackoutBar: {
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 12,
    paddingHorizontal: 16,
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "center",
    gap: 8,
  },
  blackoutBarText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
});

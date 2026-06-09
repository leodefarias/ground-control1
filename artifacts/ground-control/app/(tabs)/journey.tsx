import React, { useEffect, useRef } from "react";
import {
  ActivityIndicator,
  Animated,
  Dimensions,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useGetGameState, getGetGameStateQueryKey } from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";

const MARS_DISTANCE_KM = 225_000_000;
const { width: SCREEN_WIDTH } = Dimensions.get("window");
const MAP_WIDTH = SCREEN_WIDTH - 48;
const MAP_HEIGHT = 130;
const PLANET_SIZE = 32;

export default function JourneyScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();

  const shipXAnim = useRef(new Animated.Value(0)).current;
  const earthPulse = useRef(new Animated.Value(1)).current;
  const marsPulse = useRef(new Animated.Value(1)).current;

  const { data: state, isLoading } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 84 : insets.bottom + 58;

  const mission = state?.mission;
  const distanceKm = mission?.distanceKm ?? 0;
  const currentSol = mission?.currentSol ?? 0;
  const pct = Math.min(1, currentSol / 251);
  const targetX = pct * (MAP_WIDTH - PLANET_SIZE * 2 - 16);

  useEffect(() => {
    Animated.timing(shipXAnim, {
      toValue: targetX,
      duration: 800,
      useNativeDriver: false,
    }).start();
  }, [targetX]);

  useEffect(() => {
    const pulseEarth = () => {
      Animated.sequence([
        Animated.timing(earthPulse, { toValue: 1.15, duration: 1800, useNativeDriver: false }),
        Animated.timing(earthPulse, { toValue: 1.0, duration: 1800, useNativeDriver: false }),
      ]).start(pulseEarth);
    };
    const pulseMars = () => {
      Animated.sequence([
        Animated.timing(marsPulse, { toValue: 1.12, duration: 2200, useNativeDriver: false }),
        Animated.timing(marsPulse, { toValue: 1.0, duration: 2200, useNativeDriver: false }),
      ]).start(pulseMars);
    };
    pulseEarth();
    pulseMars();
  }, []);

  if (!missionId || isLoading) {
    return (
      <View style={[styles.centered, { backgroundColor: colors.background }]}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  const distFromMarsKm = Math.max(0, MARS_DISTANCE_KM * (1 - pct));

  const formatDist = (km: number) => {
    if (km >= 1_000_000) return `${(km / 1_000_000).toFixed(2)}M km`;
    return `${(km / 1000).toFixed(0)}K km`;
  };

  const commDelaySols = mission?.commDelay ?? 0;
  const solsToArrival = Math.max(0, 251 - (mission?.currentSol ?? 0));

  const phaseProgress = Math.min(1, (() => {
    const sol = mission?.currentSol ?? 0;
    const phase = mission?.phase ?? 1;
    if (phase === 1) return sol / 30;
    if (phase === 2) return (sol - 30) / 150;
    if (phase === 3) return (sol - 180) / 70;
    return 1;
  })());

  return (
    <View style={[styles.container, { backgroundColor: colors.background }]}>
      <ScrollView
        contentContainerStyle={[
          styles.scroll,
          { paddingTop: topPad + 8, paddingBottom: bottomPad + 16 },
        ]}
        showsVerticalScrollIndicator={false}
      >
        <Text style={[styles.screenTitle, { color: colors.primary }]}>
          TRAJETÓRIA DE VOO
        </Text>

        <View style={[styles.mapPanel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.mapLabel, { color: colors.mutedForeground }]}>
            SISTEMA SOLAR — ROTA ARES I
          </Text>

          <View style={[styles.map, { width: MAP_WIDTH, height: MAP_HEIGHT }]}>
            <View
              style={[
                styles.trajectoryLine,
                {
                  backgroundColor: colors.border,
                  top: MAP_HEIGHT / 2,
                  left: PLANET_SIZE,
                  right: PLANET_SIZE,
                },
              ]}
            />

            {Array.from({ length: 10 }).map((_, i) => (
              <View
                key={i}
                style={[
                  styles.dashTick,
                  {
                    left: PLANET_SIZE + (i + 1) * ((MAP_WIDTH - PLANET_SIZE * 2) / 11),
                    top: MAP_HEIGHT / 2 - 4,
                    backgroundColor: colors.border + "55",
                  },
                ]}
              />
            ))}

            <Animated.View
              style={[
                styles.planetGlow,
                {
                  left: -4,
                  top: MAP_HEIGHT / 2 - PLANET_SIZE / 2 - 4,
                  width: PLANET_SIZE + 8,
                  height: PLANET_SIZE + 8,
                  borderRadius: (PLANET_SIZE + 8) / 2,
                  backgroundColor: "#3399ff22",
                  transform: [{ scale: earthPulse }],
                },
              ]}
            />
            <View style={[styles.planet, { left: 0, top: MAP_HEIGHT / 2 - PLANET_SIZE / 2 - 12 }]}>
              <MaterialCommunityIcons name="earth" size={PLANET_SIZE} color="#3399ff" />
              <Text style={[styles.planetLabel, { color: "#3399ff" }]}>TERRA</Text>
            </View>

            <Animated.View
              style={[
                styles.planetGlow,
                {
                  right: -4,
                  top: MAP_HEIGHT / 2 - PLANET_SIZE / 2 - 4,
                  width: PLANET_SIZE + 8,
                  height: PLANET_SIZE + 8,
                  borderRadius: (PLANET_SIZE + 8) / 2,
                  backgroundColor: "#cc442222",
                  transform: [{ scale: marsPulse }],
                },
              ]}
            />
            <View style={[styles.planet, { right: 0, top: MAP_HEIGHT / 2 - PLANET_SIZE / 2 - 12 }]}>
              <View style={{ width: PLANET_SIZE, height: PLANET_SIZE, borderRadius: PLANET_SIZE / 2, backgroundColor: "#cc4422" }} />
              <Text style={[styles.planetLabel, { color: "#cc4422" }]}>MARTE</Text>
            </View>

            <Animated.View
              style={[
                styles.progressTrail,
                {
                  width: Animated.add(shipXAnim, PLANET_SIZE + 8) as any,
                  top: MAP_HEIGHT / 2,
                  left: PLANET_SIZE,
                  backgroundColor: colors.primary + "28",
                },
              ]}
            />

            <Animated.View
              style={[
                styles.ship,
                {
                  left: Animated.add(shipXAnim, PLANET_SIZE) as any,
                  top: MAP_HEIGHT / 2 - 14,
                  backgroundColor: colors.primary + "22",
                  borderColor: colors.primary,
                },
              ]}
            >
              <MaterialCommunityIcons name="rocket" size={16} color={colors.primary} />
            </Animated.View>
          </View>

          <View style={styles.pctRow}>
            <Text style={[styles.pctText, { color: colors.mutedForeground }]}>0%</Text>
            <Text style={[styles.pctCurrent, { color: colors.primary }]}>
              {(pct * 100).toFixed(1)}% PERCORRIDO
            </Text>
            <Text style={[styles.pctText, { color: colors.mutedForeground }]}>100%</Text>
          </View>
        </View>

        <View style={styles.dataGrid}>
          {[
            { label: "DA TERRA", value: formatDist(distanceKm), icon: "earth" as const, color: "#3399ff" },
            { label: "DE MARTE", value: formatDist(distFromMarsKm), icon: "brightness-1" as const, color: "#cc4422" },
            { label: "DELAY SINAL", value: `${commDelaySols} DIA${commDelaySols !== 1 ? "S" : ""}`, icon: "radio-tower" as const, color: colors.warning },
            { label: "CHEGADA EST.", value: `${solsToArrival} dias`, icon: "timer-sand" as const, color: colors.accent },
          ].map((item) => (
            <View
              key={item.label}
              style={[styles.dataCard, { backgroundColor: colors.card, borderColor: colors.border }]}
            >
              <MaterialCommunityIcons name={item.icon} size={20} color={item.color} />
              <Text style={[styles.dataValue, { color: item.color }]}>{item.value}</Text>
              <Text style={[styles.dataLabel, { color: colors.mutedForeground }]}>
                {item.label}
              </Text>
            </View>
          ))}
        </View>

        <View style={[styles.phasePanel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.phasePanelTitle, { color: colors.mutedForeground }]}>
            PROGRESSO DA FASE {mission?.phase ?? 1}
          </Text>
          <Text style={[styles.phaseNameText, { color: colors.accent }]}>
            {(mission?.phaseName ?? "").toUpperCase()}
          </Text>
          <View style={[styles.phaseTrack, { backgroundColor: colors.background }]}>
            <View
              style={[
                styles.phaseBar,
                { width: `${phaseProgress * 100}%` as any, backgroundColor: colors.accent },
              ]}
            />
          </View>
          <Text style={[styles.phaseProgress, { color: colors.mutedForeground }]}>
            {(phaseProgress * 100).toFixed(0)}% COMPLETO
          </Text>
        </View>

        <View style={[styles.infoPanel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.infoPanelTitle, { color: colors.mutedForeground }]}>
            DADOS DE NAVEGAÇÃO
          </Text>
          {[
            { label: "DIA MARCIANO", value: String(mission?.currentSol ?? 0) },
            { label: "FASE DA MISSÃO", value: String(mission?.phase ?? 1) },
            { label: "ATRASO COMM", value: `${mission?.commDelay ?? 0} dia${(mission?.commDelay ?? 0) !== 1 ? "s" : ""}` },
            { label: "PONTUAÇÃO", value: String(mission?.score ?? 0) },
          ].map((item) => (
            <View key={item.label} style={styles.infoRow}>
              <Text style={[styles.infoLabel, { color: colors.mutedForeground }]}>
                {item.label}
              </Text>
              <Text style={[styles.infoValue, { color: colors.foreground }]}>
                {item.value}
              </Text>
            </View>
          ))}
        </View>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  centered: { flex: 1, alignItems: "center", justifyContent: "center" },
  scroll: { paddingHorizontal: 16, gap: 14 },
  screenTitle: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
    textAlign: "center",
  },
  mapPanel: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 10,
    alignItems: "center",
  },
  mapLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    alignSelf: "flex-start",
  },
  map: { position: "relative" },
  trajectoryLine: {
    position: "absolute",
    height: 2,
  },
  dashTick: {
    position: "absolute",
    width: 1,
    height: 8,
  },
  planetGlow: {
    position: "absolute",
  },
  planet: {
    position: "absolute",
    alignItems: "center",
    gap: 2,
  },
  planetLabel: {
    fontSize: 7,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  ship: {
    position: "absolute",
    width: 28,
    height: 28,
    borderRadius: 4,
    borderWidth: 1,
    alignItems: "center",
    justifyContent: "center",
  },
  progressTrail: {
    position: "absolute",
    height: 2,
  },
  pctRow: {
    width: "100%",
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  pctText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
  },
  pctCurrent: {
    fontSize: 12,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  dataGrid: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 10,
    justifyContent: "space-between",
  },
  dataCard: {
    flex: 1,
    minWidth: "47%",
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    alignItems: "center",
    gap: 6,
  },
  dataValue: {
    fontSize: 15,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  dataLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  phasePanel: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 8,
  },
  phasePanelTitle: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  phaseNameText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  phaseTrack: {
    height: 6,
    borderRadius: 3,
    overflow: "hidden",
  },
  phaseBar: { height: "100%", borderRadius: 3 },
  phaseProgress: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    textAlign: "right",
  },
  infoPanel: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 8,
  },
  infoPanelTitle: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  infoRow: {
    flexDirection: "row",
    justifyContent: "space-between",
  },
  infoLabel: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  infoValue: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
});

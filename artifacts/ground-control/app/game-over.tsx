import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { router, useLocalSearchParams } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useGetGameState, useRequestAdvisor, getGetGameStateQueryKey } from "@workspace/api-client-react";
import type { AdvisorResponse } from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";

export default function GameOverScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId, clearMission } = useMission();
  const params = useLocalSearchParams<{ reason?: string }>();
  const [debrief, setDebrief] = useState<AdvisorResponse | null>(null);
  const [loadingDebrief, setLoadingDebrief] = useState(true);

  const { data: state } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
    },
  });

  const { mutate: requestAdvisor } = useRequestAdvisor({
    mutation: {
      onSuccess: (data) => {
        setDebrief(data);
        setLoadingDebrief(false);
      },
      onError: () => {
        setLoadingDebrief(false);
      },
    },
  });

  useEffect(() => {
    if (missionId) {
      requestAdvisor({ data: { mission_id: missionId } });
    } else {
      setLoadingDebrief(false);
    }
  }, [missionId]);

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 34 : insets.bottom;

  const deadCrew = state?.crew.filter((c) => c.status === "incapacitated") ?? [];
  const score = state?.mission.score ?? 0;
  const sols = state?.mission.currentSol ?? 0;
  const reasonText = params.reason ?? state?.gameOverReason ?? "Falha crítica da missão";
  const isVictory = reasonText.startsWith("VITÓRIA") || sols >= 251;

  const palette = isVictory
    ? {
        bg: "#00120a",
        primary: "#00ff88",
        secondary: "#88ffcc",
        muted: "#446655",
        panelBg: "#02180f",
        panelBorder: "#003322",
        title: "MISSÃO BEM-SUCEDIDA",
        icon: "rocket-launch" as const,
      }
    : {
        bg: "#0d0000",
        primary: "#ff3333",
        secondary: "#ff6666",
        muted: "#aa5555",
        panelBg: "#0a0505",
        panelBorder: "#3a0000",
        title: "MISSÃO ENCERRADA",
        icon: "alert-octagon" as const,
      };

  const handleNewMission = () => {
    clearMission();
    router.replace("/briefing");
  };

  const scoreRating =
    score >= 500 ? "LENDÁRIO" :
    score >= 300 ? "EXCELENTE" :
    score >= 150 ? "BOM" :
    score >= 50 ? "ADEQUADO" : "CRÍTICO";

  return (
    <View style={[styles.container, { backgroundColor: palette.bg }]}>
      <ScrollView
        contentContainerStyle={[
          styles.scroll,
          { paddingTop: topPad + 20, paddingBottom: bottomPad + 20 },
        ]}
        showsVerticalScrollIndicator={false}
      >
        <MaterialCommunityIcons name={palette.icon} size={48} color={palette.primary} />

        <Text style={[styles.title, { color: palette.primary }]}>
          {palette.title}
        </Text>

        <Text style={[styles.subtitle, { color: palette.secondary }]}>
          {reasonText}
        </Text>

        <View style={[styles.panel, { backgroundColor: palette.panelBg, borderColor: palette.panelBorder }]}>
          <Text style={[styles.panelTitle, { color: palette.primary }]}>
            ESTATÍSTICAS FINAIS
          </Text>
          <View style={styles.statRow}>
            <Text style={[styles.statLabel, { color: palette.muted }]}>SOLS COMPLETADOS</Text>
            <Text style={[styles.statValue, { color: palette.secondary }]}>{sols}</Text>
          </View>
          <View style={styles.statRow}>
            <Text style={[styles.statLabel, { color: palette.muted }]}>PONTUAÇÃO FINAL</Text>
            <Text style={[styles.statValue, { color: palette.secondary }]}>{score}</Text>
          </View>
          <View style={styles.statRow}>
            <Text style={[styles.statLabel, { color: palette.muted }]}>AVALIAÇÃO</Text>
            <Text style={[styles.statValue, { color: palette.primary }]}>{scoreRating}</Text>
          </View>
        </View>

        {!isVictory && deadCrew.length > 0 && (
          <View style={[styles.panel, { backgroundColor: palette.panelBg, borderColor: palette.panelBorder }]}>
            <Text style={[styles.panelTitle, { color: palette.primary }]}>
              MEMORIAL DA TRIPULAÇÃO
            </Text>
            {deadCrew.map((c) => (
              <View key={c.id} style={styles.memorialRow}>
                <MaterialCommunityIcons name="cross" size={14} color="#660000" />
                <Text style={[styles.memorialName, { color: palette.secondary }]}>
                  {c.crewName}
                </Text>
                <Text style={[styles.memorialRole, { color: palette.muted }]}>
                  {c.role}
                </Text>
              </View>
            ))}
          </View>
        )}

        <View style={[styles.panel, { backgroundColor: palette.panelBg, borderColor: palette.panelBorder }]}>
          <View style={styles.debriefHeader}>
            <MaterialCommunityIcons name="brain" size={16} color={palette.primary} />
            <Text style={[styles.panelTitle, { color: palette.primary }]}>
              DEBRIEFING FINAL — CONSULTOR JPL
            </Text>
          </View>

          {loadingDebrief ? (
            <View style={styles.debriefLoading}>
              <ActivityIndicator color={palette.primary} />
              <Text style={[styles.debriefLoadingText, { color: palette.muted }]}>
                GERANDO ANÁLISE FINAL...
              </Text>
            </View>
          ) : debrief ? (
            <View style={styles.debriefContent}>
              <View style={styles.debriefMetaRow}>
                <View style={[styles.situacaoBadge, {
                  backgroundColor: "#330000",
                  borderColor: debrief.risco_missao > 70 ? "#ff3333" : "#ff8800",
                }]}>
                  <Text style={[styles.situacaoText, {
                    color: debrief.risco_missao > 70 ? "#ff3333" : "#ff8800",
                  }]}>
                    {debrief.situacao_geral}
                  </Text>
                </View>
                <Text style={[styles.riskText, {
                  color: debrief.risco_missao > 70 ? "#ff3333" : "#ffaa00",
                }]}>
                  RISCO: {Math.round(debrief.risco_missao)}%
                </Text>
              </View>

              <Text style={[styles.debriefText, { color: "#bb7777" }]}>
                {debrief.avaliacao}
              </Text>

              {debrief.nota_cientifica && (
                <Text style={[styles.debriefNote, { color: "#886655", borderColor: "#440000" }]}>
                  NOTA CIENTÍFICA: {debrief.nota_cientifica}
                </Text>
              )}
            </View>
          ) : (
            <Text style={[styles.debriefText, { color: palette.muted }]}>
              {"A missão ARES I chegou ao fim. O controle em terra fará uma análise " +
                "completa de todos os dados coletados durante o voo. Os aprendizados " +
                "desta missão serão fundamentais para as próximas expedições a Marte.\n\n" +
                `Em ${sols} dias de operação, a equipe JPL demonstrou dedicação e ` +
                "profissionalismo. A exploração espacial continua."}
            </Text>
          )}
        </View>

        <TouchableOpacity
          style={[styles.newButton, { borderColor: palette.primary, backgroundColor: palette.bg }]}
          onPress={handleNewMission}
          activeOpacity={0.8}
        >
          <Text style={[styles.newButtonText, { color: palette.primary }]}>
            NOVA MISSÃO
          </Text>
        </TouchableOpacity>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  scroll: {
    paddingHorizontal: 20,
    alignItems: "center",
    gap: 20,
  },
  title: {
    fontSize: 26,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
    textAlign: "center",
  },
  subtitle: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    textAlign: "center",
  },
  panel: {
    width: "100%",
    borderWidth: 1,
    borderRadius: 4,
    padding: 16,
    gap: 10,
  },
  panelTitle: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
  },
  statRow: {
    flexDirection: "row",
    justifyContent: "space-between",
  },
  statLabel: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  statValue: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  memorialRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  memorialName: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    flex: 1,
  },
  memorialRole: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  debriefHeader: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  debriefLoading: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
    paddingVertical: 8,
  },
  debriefLoadingText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  debriefContent: {
    gap: 10,
  },
  debriefMetaRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  situacaoBadge: {
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 8,
    paddingVertical: 3,
  },
  situacaoText: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  riskText: {
    fontSize: 11,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  debriefText: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 18,
  },
  debriefNote: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 16,
    borderTopWidth: 1,
    paddingTop: 8,
  },
  newButton: {
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 16,
    paddingHorizontal: 48,
    alignItems: "center",
    marginTop: 8,
  },
  newButtonText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
  },
});

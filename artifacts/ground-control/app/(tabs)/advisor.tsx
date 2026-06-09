import React, { useState } from "react";
import {
  ActivityIndicator,
  Alert,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import * as Haptics from "expo-haptics";
import { useRequestAdvisor } from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import type { AdvisorResponse } from "@workspace/api-client-react";

const SITUACAO_COLORS: Record<string, string> = {
  NOMINAL: "#00ff88",
  "ATENÇÃO": "#ff8800",
  CRÍTICO: "#ff3333",
  EMERGÊNCIA: "#ff0000",
  BLACKOUT: "#aa00ff",
};

function AnalysisPanel({ analysis }: { analysis: AdvisorResponse }) {
  const colors = useColors();
  const situacaoColor = SITUACAO_COLORS[analysis.situacao_geral] ?? colors.accent;
  const riskColor =
    analysis.risco_missao > 70 ? colors.destructive :
    analysis.risco_missao > 40 ? colors.warning : colors.primary;

  return (
    <View style={[panelStyles.container, { backgroundColor: colors.card, borderColor: colors.border }]}>
      <View style={panelStyles.headerRow}>
        <View style={[panelStyles.situacaoBadge, { backgroundColor: situacaoColor + "22", borderColor: situacaoColor }]}>
          <Text style={[panelStyles.situacaoText, { color: situacaoColor }]}>
            {analysis.situacao_geral}
          </Text>
        </View>
        <View style={panelStyles.riskRow}>
          <Text style={[panelStyles.riskLabel, { color: colors.mutedForeground }]}>RISCO</Text>
          <Text style={[panelStyles.riskValue, { color: riskColor }]}>
            {Math.round(analysis.risco_missao)}%
          </Text>
        </View>
      </View>

      <View style={[panelStyles.section, { borderColor: colors.border }]}>
        <Text style={[panelStyles.sectionLabel, { color: colors.mutedForeground }]}>
          AVALIAÇÃO
        </Text>
        <Text style={[panelStyles.bodyText, { color: colors.foreground }]}>
          {analysis.avaliacao}
        </Text>
      </View>

      <View style={[panelStyles.section, { borderColor: colors.border }]}>
        <Text style={[panelStyles.sectionLabel, { color: colors.mutedForeground }]}>
          PRIORIDADES
        </Text>
        {analysis.prioridades.map((p, i) => (
          <View key={i} style={panelStyles.priorityRow}>
            <View style={[panelStyles.urgenciaChip, {
              backgroundColor: p.urgencia === "ALTA" ? colors.destructive + "22" :
                              p.urgencia === "MÉDIA" ? colors.warning + "22" : colors.secondary,
              borderColor: p.urgencia === "ALTA" ? colors.destructive :
                          p.urgencia === "MÉDIA" ? colors.warning : colors.border,
            }]}>
              <Text style={[panelStyles.urgenciaText, {
                color: p.urgencia === "ALTA" ? colors.destructive :
                       p.urgencia === "MÉDIA" ? colors.warning : colors.mutedForeground,
              }]}>
                {p.urgencia}
              </Text>
            </View>
            <View style={panelStyles.priorityContent}>
              <Text style={[panelStyles.acaoText, { color: colors.accent }]}>{p.acao}</Text>
              <Text style={[panelStyles.motivoText, { color: colors.secondaryForeground }]}>
                {p.motivo}
              </Text>
            </View>
          </View>
        ))}
      </View>

      <View style={[panelStyles.section, { borderColor: colors.border }]}>
        <Text style={[panelStyles.sectionLabel, { color: colors.mutedForeground }]}>
          NOTA CIENTÍFICA
        </Text>
        <Text style={[panelStyles.bodyText, { color: colors.secondaryForeground }]}>
          {analysis.nota_cientifica}
        </Text>
      </View>

      <View style={panelStyles.metaRow}>
        <Text style={[panelStyles.metaText, { color: colors.mutedForeground }]}>
          {analysis.distancia_terra}
        </Text>
        <Text style={[panelStyles.metaText, { color: colors.mutedForeground }]}>
          {analysis.tempo_sinal}
        </Text>
      </View>
    </View>
  );
}

const panelStyles = StyleSheet.create({
  container: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 14,
    gap: 12,
  },
  headerRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  situacaoBadge: {
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  situacaoText: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  riskRow: { alignItems: "flex-end" },
  riskLabel: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  riskValue: {
    fontSize: 20,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  section: {
    borderTopWidth: 1,
    paddingTop: 10,
    gap: 8,
  },
  sectionLabel: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
  },
  bodyText: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 18,
  },
  priorityRow: {
    flexDirection: "row",
    gap: 10,
    alignItems: "flex-start",
  },
  urgenciaChip: {
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 6,
    paddingVertical: 3,
    alignSelf: "flex-start",
  },
  urgenciaText: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  priorityContent: { flex: 1, gap: 2 },
  acaoText: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  motivoText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 14,
  },
  metaRow: {
    flexDirection: "row",
    justifyContent: "space-between",
  },
  metaText: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
});

export default function AdvisorScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();
  const [analyses, setAnalyses] = useState<AdvisorResponse[]>([]);
  const [expandedIndex, setExpandedIndex] = useState<number | null>(null);

  const { mutate: requestAnalysis, isPending } = useRequestAdvisor({
    mutation: {
      onSuccess: (data) => {
        setAnalyses((prev) => [data, ...prev].slice(0, 3));
        setExpandedIndex(0);
        Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);
      },
      onError: () => {
        Alert.alert("Erro", "Falha ao obter análise do Advisor.");
      },
    },
  });

  const handleRequest = () => {
    if (!missionId) return;
    Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Medium);
    requestAnalysis({ data: { mission_id: missionId } });
  };

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 84 : insets.bottom + 58;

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
          ADVISOR JPL
        </Text>
        <Text style={[styles.subtitle, { color: colors.mutedForeground }]}>
          INTELIGÊNCIA ARTIFICIAL — MISSÃO ARES I
        </Text>

        <TouchableOpacity
          style={[
            styles.requestButton,
            {
              backgroundColor: isPending ? colors.border : colors.primary + "22",
              borderColor: isPending ? colors.border : colors.primary,
            },
          ]}
          onPress={handleRequest}
          disabled={isPending || !missionId}
          activeOpacity={0.8}
        >
          {isPending ? (
            <View style={styles.requestRow}>
              <ActivityIndicator size="small" color={colors.primary} />
              <Text style={[styles.requestText, { color: colors.primary }]}>
                ANALISANDO...
              </Text>
            </View>
          ) : (
            <View style={styles.requestRow}>
              <MaterialCommunityIcons name="brain" size={18} color={colors.primary} />
              <Text style={[styles.requestText, { color: colors.primary }]}>
                SOLICITAR ANÁLISE
              </Text>
            </View>
          )}
        </TouchableOpacity>

        {analyses.length === 0 && !isPending && (
          <View style={[styles.emptyPanel, { backgroundColor: colors.card, borderColor: colors.border }]}>
            <MaterialCommunityIcons name="brain" size={32} color={colors.border} />
            <Text style={[styles.emptyText, { color: colors.mutedForeground }]}>
              Nenhuma análise realizada ainda.
            </Text>
            <Text style={[styles.emptySubText, { color: colors.mutedForeground }]}>
              Solicite uma análise para receber orientações táticas do JPL.
            </Text>
          </View>
        )}

        {analyses.map((analysis, i) => (
          <View key={i}>
            {i > 0 && (
              <TouchableOpacity
                style={[styles.collapseHeader, { borderColor: colors.border }]}
                onPress={() => setExpandedIndex(expandedIndex === i ? null : i)}
              >
                <Text style={[styles.collapseTitle, { color: colors.mutedForeground }]}>
                  ANÁLISE #{i + 1} — {analysis.situacao_geral}
                </Text>
                <MaterialCommunityIcons
                  name={expandedIndex === i ? "chevron-up" : "chevron-down"}
                  size={16}
                  color={colors.mutedForeground}
                />
              </TouchableOpacity>
            )}
            {(i === 0 || expandedIndex === i) && (
              <AnalysisPanel analysis={analysis} />
            )}
          </View>
        ))}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  scroll: { paddingHorizontal: 16, gap: 14 },
  screenTitle: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
    textAlign: "center",
  },
  subtitle: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    textAlign: "center",
    marginTop: -8,
  },
  requestButton: {
    borderWidth: 2,
    borderRadius: 4,
    paddingVertical: 16,
    alignItems: "center",
  },
  requestRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  requestText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
  },
  emptyPanel: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 24,
    alignItems: "center",
    gap: 10,
  },
  emptyText: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    textAlign: "center",
  },
  emptySubText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    textAlign: "center",
    lineHeight: 16,
  },
  collapseHeader: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
  },
  collapseTitle: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
});

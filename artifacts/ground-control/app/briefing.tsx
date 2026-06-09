import React, { useState } from "react";
import {
  ActivityIndicator,
  Alert,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from "react-native";
import { router } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useQueryClient } from "@tanstack/react-query";
import { useStartMission } from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import { useSoundContext } from "@/context/SoundContext";

const CREW_ROSTER = [
  {
    id: "cmd",
    name: "Cmdt. Ana Ribeiro",
    role: "Comandante",
    icon: "shield-account" as const,
    personality: "Liderança calma sob pressão. Tomada de decisão racional.",
  },
  {
    id: "plt",
    name: "Cap. Diego Mendes",
    role: "Piloto",
    icon: "airplane" as const,
    personality: "Precisão técnica. Reflexos rápidos em emergências.",
  },
  {
    id: "eng",
    name: "Eng. Priya Sharma",
    role: "Engenheira",
    icon: "wrench" as const,
    personality: "Criativa em soluções improvisadas. Alta resiliência.",
  },
  {
    id: "sci",
    name: "Dr. Yuki Tanaka",
    role: "Cientista",
    icon: "flask" as const,
    personality: "Curiosidade insaciável. Foco em descobertas históricas.",
  },
  {
    id: "med",
    name: "Dra. Layla Hassan",
    role: "Médica",
    icon: "medical-bag" as const,
    personality: "Empática com a tripulação. Decisões difíceis sem hesitação.",
  },
  {
    id: "geo",
    name: "Dr. Carlos Oliveira",
    role: "Geólogo",
    icon: "earth" as const,
    personality: "Paciente e metódico. Especialista em terreno marciano.",
  },
];

const MISSION_PARAMS = [
  { label: "MISSÃO", value: "ARES I" },
  { label: "DESTINO", value: "MARTE" },
  { label: "DURAÇÃO EST.", value: "251 DIAS" },
  { label: "DISTÂNCIA", value: "225 MI KM" },
  { label: "TRIPULAÇÃO", value: "6 PESSOAS" },
];

function StatBar({
  label,
  value,
  barColor,
}: {
  label: string;
  value: number;
  barColor: string;
}) {
  const colors = useColors();
  const pct = Math.max(0, Math.min(100, value)) / 100;

  return (
    <View style={barStyles.container}>
      <View style={barStyles.labelRow}>
        <Text style={[barStyles.label, { color: colors.mutedForeground }]}>{label}</Text>
        <Text style={[barStyles.value, { color: barColor }]}>{Math.round(value)}%</Text>
      </View>
      <View style={[barStyles.track, { backgroundColor: colors.background }]}>
        <View style={[barStyles.fill, { width: `${pct * 100}%` as any, backgroundColor: barColor }]} />
      </View>
    </View>
  );
}

const barStyles = StyleSheet.create({
  container: { gap: 4 },
  labelRow: { flexDirection: "row", justifyContent: "space-between" },
  label: { fontSize: 8, fontFamily: "ShareTechMono_400Regular", letterSpacing: 1 },
  value: { fontSize: 9, fontFamily: "ShareTechMono_400Regular" },
  track: { height: 3, borderRadius: 2, overflow: "hidden" },
  fill: { height: "100%", borderRadius: 2 },
});

export default function BriefingScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { setMission } = useMission();
  const queryClient = useQueryClient();
  const { playClick } = useSoundContext();
  const [callsign, setCallsign] = useState("");

  const { mutate: startMission, isPending } = useStartMission({
    mutation: {
      onSuccess: (data) => {
        const id = data.mission.id;
        const name = callsign.trim() || "Diretor";
        // O backend devolve o JWT do jogador no início da missão (slide 12).
        const token = (data as { token?: string }).token;
        setMission(id, name, token);
        void queryClient.invalidateQueries().catch(() => {});
        router.replace("/(tabs)");
      },
      onError: () => {
        Alert.alert("Erro", "Não foi possível iniciar a missão. Verifique a conexão.");
      },
    },
  });

  const handleStart = () => {
    playClick();
    const name = callsign.trim() || "Diretor";
    startMission({ data: { player_name: name } });
  };

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 34 : insets.bottom;

  return (
    <View style={[styles.container, { backgroundColor: colors.background }]}>
      <ScrollView
        contentContainerStyle={[
          styles.scroll,
          { paddingTop: topPad + 16, paddingBottom: bottomPad + 16 },
        ]}
        showsVerticalScrollIndicator={false}
      >
        <Text style={[styles.header, { color: colors.primary }]}>
          BRIEFING DA MISSÃO
        </Text>
        <Text style={[styles.subheader, { color: colors.mutedForeground }]}>
          ARES I — MISSÃO UNIDIRECIONAL A MARTE
        </Text>

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelTitle, { color: colors.accent }]}>
            PARÂMETROS DA MISSÃO
          </Text>
          {MISSION_PARAMS.map((p) => (
            <View key={p.label} style={styles.paramRow}>
              <Text style={[styles.paramLabel, { color: colors.mutedForeground }]}>
                {p.label}
              </Text>
              <Text style={[styles.paramValue, { color: colors.foreground }]}>
                {p.value}
              </Text>
            </View>
          ))}
        </View>

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelTitle, { color: colors.accent }]}>
            BRIEFING OPERACIONAL
          </Text>
          <Text style={[styles.briefingText, { color: colors.secondaryForeground }]}>
            {"Você é o Diretor de Missão no Laboratório de Propulsão a Jato (JPL) da NASA. " +
              "A tripulação ARES I parte em missão unidirecional para Marte.\n\n" +
              "Sua responsabilidade: manter a missão operacional por 251 dias, " +
              "gerenciar recursos críticos, responder a crises e coordenar a tripulação " +
              "através de um sistema de comunicação com atraso crescente.\n\n" +
              "A missão avança em dias marcianos em tempo real. O atraso no sinal aumenta " +
              "conforme a nave se afasta da Terra. Durante tempestades solares, a comunicação " +
              "será completamente interrompida — a tripulação precisará agir autonomamente."}
          </Text>
        </View>

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelTitle, { color: colors.warning }]}>
            PROTOCOLO DE AUTONOMIA
          </Text>
          <Text style={[styles.briefingText, { color: colors.secondaryForeground }]}>
            {"Quando uma crise surgir, responda enviando a ordem correspondente no Centro de " +
              "Ordens. Cada evento crítico tem um prazo.\n\n" +
              "ATENÇÃO: se você ignorar uma crise ativa por vários dias, a tripulação agirá por " +
              "conta própria — sem autorização da Terra — para se proteger. Essas ações autônomas " +
              "resolvem apenas parte do problema e custam pontuação. Mantenha-se à frente das " +
              "crises para preservar o controle e o placar da missão."}
          </Text>
        </View>

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelTitle, { color: colors.accent }]}>
            TRIPULAÇÃO (ROSTER)
          </Text>
          <View style={styles.crewGrid}>
            {CREW_ROSTER.map((member) => (
              <View
                key={member.id}
                style={[styles.crewCard, { borderColor: colors.border, backgroundColor: colors.secondary }]}
              >
                <View style={styles.crewHeader}>
                  <MaterialCommunityIcons
                    name={member.icon}
                    size={24}
                    color={colors.primary}
                  />
                  <View>
                    <Text style={[styles.crewName, { color: colors.foreground }]}>
                      {member.name}
                    </Text>
                    <Text style={[styles.crewRole, { color: colors.accent }]}>
                      {member.role.toUpperCase()}
                    </Text>
                  </View>
                </View>
                <Text style={[styles.crewPersonality, { color: colors.secondaryForeground }]}>
                  {member.personality}
                </Text>
                <View style={styles.initialStats}>
                  <StatBar label="SAÚDE" value={100} barColor={colors.primary} />
                  <StatBar label="MORAL" value={85} barColor={colors.primary} />
                </View>
              </View>
            ))}
          </View>
        </View>

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelTitle, { color: colors.accent }]}>
            SEU IDENTIFICADOR
          </Text>
          <Text style={[styles.inputLabel, { color: colors.mutedForeground }]}>
            NOME DO DIRETOR
          </Text>
          <TextInput
            style={[
              styles.input,
              {
                backgroundColor: colors.background,
                borderColor: colors.border,
                color: colors.primary,
                fontFamily: "ShareTechMono_400Regular",
              },
            ]}
            value={callsign}
            onChangeText={setCallsign}
            placeholder="Diretor..."
            placeholderTextColor={colors.mutedForeground}
            maxLength={24}
            autoCorrect={false}
            autoCapitalize="words"
          />
        </View>

        <TouchableOpacity
          style={[
            styles.startButton,
            {
              backgroundColor: isPending ? colors.border : colors.primary,
              borderColor: colors.primary,
            },
          ]}
          onPress={handleStart}
          disabled={isPending}
          activeOpacity={0.8}
        >
          {isPending ? (
            <ActivityIndicator color={colors.background} />
          ) : (
            <Text style={[styles.startButtonText, { color: colors.primaryForeground }]}>
              INICIAR MISSÃO
            </Text>
          )}
        </TouchableOpacity>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  scroll: { paddingHorizontal: 16, gap: 16 },
  header: {
    fontSize: 22,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
    textAlign: "center",
  },
  subheader: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    textAlign: "center",
    marginTop: -8,
  },
  panel: {
    borderRadius: 4,
    borderWidth: 1,
    padding: 16,
    gap: 10,
  },
  panelTitle: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
  },
  paramRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  paramLabel: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  paramValue: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  briefingText: {
    fontSize: 13,
    lineHeight: 20,
    fontFamily: "ShareTechMono_400Regular",
  },
  crewGrid: {
    gap: 8,
  },
  crewCard: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 10,
  },
  crewHeader: {
    flexDirection: "row",
    alignItems: "center",
    gap: 12,
  },
  crewName: {
    fontSize: 13,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  crewRole: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  crewPersonality: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 14,
  },
  initialStats: {
    gap: 6,
    borderTopWidth: 1,
    borderTopColor: "#ffffff11",
    paddingTop: 8,
  },
  inputLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  input: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    fontSize: 14,
    letterSpacing: 2,
  },
  startButton: {
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 16,
    alignItems: "center",
    justifyContent: "center",
    marginTop: 8,
  },
  startButtonText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
  },
});

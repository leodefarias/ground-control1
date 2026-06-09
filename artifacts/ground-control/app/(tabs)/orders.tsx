import React, { useEffect, useState } from "react";
import {
  ActivityIndicator,
  Alert,
  Animated,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { useLocalSearchParams } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import * as Haptics from "expo-haptics";
import { useQueryClient } from "@tanstack/react-query";
import {
  useGetGameState,
  useGetOrders,
  useSendOrder,
  getGetGameStateQueryKey,
  getGetOrdersQueryKey,
} from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import { useSounds } from "@/hooks/useSounds";
import { useSoundContext } from "@/context/SoundContext";
import { EVENT_ORDER_TYPES } from "@/constants/events";
import { formatMissionElapsed } from "@/utils/formatTime";

const TICK_SECONDS = 24;

type OrderDef = {
  type: string;
  name: string;
  icon: React.ComponentProps<typeof MaterialCommunityIcons>["name"];
  short: string;
  details: string;
  resolves: string;
  crew: boolean;
};

const ORDER_TYPES: OrderDef[] = [
  {
    type: "repair",
    name: "REPARO",
    icon: "wrench",
    short: "Protocolo de manutenção emergencial — consome 2 peças sobressalentes.",
    details:
      "O tripulante designado usa 2 peças sobressalentes para restaurar um sistema danificado. Sem peças disponíveis, o reparo falha e o sistema permanece comprometido. Trabalho físico aumenta fadiga.",
    resolves: "Falha de Equipamento, Vazamento de O₂, Brecha no Casco, Impacto de Micrometeoritos",
    crew: true,
  },
  {
    type: "med_check",
    name: "VER. MÉDICA",
    icon: "medical-bag",
    short: "Avaliação médica — consome 1 medkit, restaura saúde.",
    details:
      "Dra. Osei avalia o tripulante selecionado. Consome 1 medkit e restaura saúde. Estabiliza casos críticos.",
    resolves: "Emergência Médica",
    crew: true,
  },
  {
    type: "boost_morale",
    name: "ELEVAR MORAL",
    icon: "heart-pulse",
    short: "Protocolo de coesão — sessão coletiva de bem-estar psicológico.",
    details:
      "Atividade coletiva (música, jogos, chamada à Terra). Eleva moral e reduz fadiga apenas de tripulantes livres. Quem estiver executando tarefa fica de fora.",
    resolves: "Crise Psicológica, Deriva Psicológica",
    crew: true,
  },
  {
    type: "science",
    name: "CIÊNCIA",
    icon: "flask",
    short: "Experimento científico — +30 pontuação.",
    details:
      "Equipe científica realiza experimentos. Dá pontuação extra e melhora o moral do cientista designado.",
    resolves: "—",
    crew: true,
  },
  {
    type: "exercise",
    name: "EXERCÍCIO",
    icon: "run-fast",
    short: "Protocolo físico — +5 saúde geral.",
    details:
      "Combate atrofia muscular no espaço. Aumenta a saúde dos tripulantes livres. Quem estiver executando tarefa fica de fora.",
    resolves: "—",
    crew: false,
  },
  {
    type: "rest",
    name: "DESCANSO",
    icon: "sleep",
    short: "Descanso obrigatório — reduz 30 de fadiga de toda a tripulação.",
    details:
      "Período de descanso forçado. Reduz 30 pontos de fadiga apenas dos tripulantes livres. Quem estiver executando tarefa continua trabalhando e não descansa.",
    resolves: "—",
    crew: false,
  },
  {
    type: "ration",
    name: "RACIONAMENTO",
    icon: "food-apple",
    short: "Reforça reservas — +8 comida, +6 água.",
    details:
      "Redistribui estoques e restringe rações. Aumenta imediatamente as reservas de comida (+8) e água (+6). Use quando os estoques estiverem baixos.",
    resolves: "—",
    crew: false,
  },
  {
    type: "power_save",
    name: "ECONOMIA",
    icon: "lightning-bolt",
    short: "Consolida energia — +20 energia.",
    details:
      "Desliga sistemas não-essenciais e consolida as reservas de energia (+20). Use durante surtos elétricos ou quando a energia estiver crítica.",
    resolves: "Surto de Energia",
    crew: false,
  },
  {
    type: "nav_correct",
    name: "CORREÇÃO NAV",
    icon: "compass",
    short: "Queima de combustível para corrigir rota.",
    details:
      "Queima motores para corrigir a trajetória. Consome combustível. Necessária quando há desvio de navegação.",
    resolves: "Anomalia de Navegação",
    crew: false,
  },
  {
    type: "emergency",
    name: "EMERGÊNCIA",
    icon: "alert-octagon",
    short: "Protocolo ALPHA — toda tripulação em posição de contingência imediata.",
    details:
      "Protocolo geral para crises agudas. Só tripulantes livres respondem; quem está em tarefa mantém a atividade crítica em andamento.",
    resolves: "Tempestade Solar (mitiga)",
    crew: false,
  },
  {
    type: "diag_solar",
    name: "DIAG. PAINÉIS",
    icon: "solar-panel",
    short: "Otimiza painéis solares — +5 energia.",
    details: "Varredura completa nos sistemas de captação solar. Aumenta a reserva de energia.",
    resolves: "—",
    crew: true,
  },
  {
    type: "med_eval",
    name: "ROTINA MÉDICA",
    icon: "stethoscope",
    short: "Check-up de rotina — +10 saúde.",
    details: "Avaliação preventiva de saúde para garantir integridade física durante o trânsito.",
    resolves: "—",
    crew: true,
  },
  {
    type: "nav_burn",
    name: "CALIBRAÇÃO NAV",
    icon: "target",
    short: "Ajuste fino de rota — consome 1 combustível.",
    details: "Pequenos ajustes de trajetória para economizar tempo e combustível futuro.",
    resolves: "—",
    crew: true,
  },
  {
    type: "life_supp",
    name: "SIST. SUPORTE",
    icon: "fan",
    short: "Manutenção de filtros — +5 oxigênio.",
    details: "Limpeza e calibração dos filtros de reciclagem de oxigênio.",
    resolves: "—",
    crew: true,
  },
  {
    type: "science_exp",
    name: "EXP. SEMANAL",
    icon: "microscope",
    short: "Coleta de dados — +40 pontuação.",
    details: "Realização de experimentos biológicos e físicos em microgravidade.",
    resolves: "—",
    crew: true,
  },
  {
    type: "inventory_check",
    name: "INVENTÁRIO",
    icon: "clipboard-edit-outline",
    short: "Organizar peças — +2 peças, +1 medkit.",
    details: "Uma busca profunda por componentes mal alocados e organização do estoque. Recupera recursos limitados, mas aumenta a fadiga.",
    resolves: "—",
    crew: true,
  },
];

export default function OrdersScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();
  const queryClient = useQueryClient();
  const { play } = useSounds();
  const { playClick } = useSoundContext();
  const { preselect, checklistId, eventId } = useLocalSearchParams<{
    preselect?: string;
    checklistId?: string;
    eventId?: string;
  }>();

  const [selectedType, setSelectedType] = useState<string | null>(null);
  const [selectedCrew, setSelectedCrew] = useState<string | null>(null);
  // Checklist/event item bound to the CURRENT selection. Kept in state (not read
  // straight from the URL params on transmit) so a stale param from a previous
  // navigation can never be attached to a freshly-picked order.
  const [selectedChecklistId, setSelectedChecklistId] = useState<string | null>(null);
  const [selectedEventId, setSelectedEventId] = useState<string | null>(null);
  const [transmitting, setTransmitting] = useState(false);
  const [success, setSuccess] = useState(false);
  const borderAnim = new Animated.Value(0);

  // Apply whenever the navigation params change (the tab screen stays mounted,
  // so this must re-run on every tap from the home checklist / event alert, not
  // just the first one). Binds the order type AND its target ids together.
  useEffect(() => {
    if (preselect && ORDER_TYPES.some((o) => o.type === preselect)) {
      setSelectedType(preselect);
      setSelectedChecklistId(checklistId ?? null);
      setSelectedEventId(eventId ?? null);
      setSelectedCrew(null);
    }
  }, [preselect, checklistId, eventId]);

  const { data: state } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });
  const { data: ordersData, refetch: refetchOrders } = useGetOrders(missionId ?? "", {
    query: {
      queryKey: getGetOrdersQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 15_000,
    },
  });

  const { mutate: sendOrder } = useSendOrder({
    mutation: {
      onMutate: () => {
        setTransmitting(true);
        setSuccess(false);
        Animated.loop(
          Animated.sequence([
            Animated.timing(borderAnim, { toValue: 1, duration: 300, useNativeDriver: true }),
            Animated.timing(borderAnim, { toValue: 0, duration: 300, useNativeDriver: true }),
          ]),
          { iterations: 6 }
        ).start();
      },
      onSuccess: () => {
        setTransmitting(false);
        setSuccess(true);
        setSelectedType(null);
        setSelectedCrew(null);
        setSelectedChecklistId(null);
        setSelectedEventId(null);
        play("orderSent");
        Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success);
        void queryClient.invalidateQueries({ queryKey: getGetGameStateQueryKey(missionId ?? "") }).catch(() => {});
        void refetchOrders().catch(() => {});
        setTimeout(() => setSuccess(false), 2000);
      },
      onError: (err: unknown) => {
        setTransmitting(false);
        const msg = (err as Error)?.message ?? "Erro ao transmitir";
        Alert.alert("Erro de Transmissão", msg);
      },
    },
  });

  const handleTransmit = () => {
    if (!selectedType || !missionId) return;
    const orderDef = ORDER_TYPES.find((o) => o.type === selectedType);
    if (orderDef?.crew && !selectedCrew) {
      Alert.alert("Selecione a Tripulação", "Esta ordem requer um membro da tripulação.");
      return;
    }
    sendOrder({
      data: {
        mission_id: missionId,
        order_type: selectedType,
        target_crew_id: selectedCrew ?? undefined,
        checklist_id: selectedChecklistId ?? undefined,
        event_id: selectedEventId ?? undefined,
      },
    });
  };

  const crew = state?.crew ?? [];
  const pendingOrders = ordersData?.pending ?? [];
  const executingOrders = ordersData?.executing ?? [];
  const completedOrders = (ordersData?.completed ?? []).slice(0, 10);
  const failedOrders = (ordersData?.failed ?? []).slice(0, 10);
  const currentSol = state?.mission?.currentSol ?? 0;
  const currentPhase = state?.mission?.phase ?? 1;
  const commDelay = state?.mission?.commDelay ?? 1;
  const activeAlerts = (state?.activeEvents ?? []).filter(
    (e) => e.severity !== "positive" && EVENT_ORDER_TYPES[e.eventName]
  );
  const highlightedTypes = new Set(activeAlerts.map((e) => EVENT_ORDER_TYPES[e.eventName]));
  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 84 : insets.bottom + 58;

  const selectedOrderDef = ORDER_TYPES.find((o) => o.type === selectedType);

  const [pendingSecs, setPendingSecs] = useState<Record<string, number>>({});

  useEffect(() => {
    const tick = () => {
      if (!state?.mission || !pendingOrders.length) return;
      const now = Date.now();
      const updatedMs = new Date(state.mission.updatedAt as string | Date).getTime();
      const nextTickThreshold = state.mission.inBlackout ? 15000 : TICK_SECONDS * 1000;
      const msUntilNextTick = Math.max(0, nextTickThreshold - (now - updatedMs));

      const newMap: Record<string, number> = {};
      for (const o of pendingOrders) {
        // dynamic remaining turns = executesAtTurn - currentTurn
        const remainingTurns = Math.max(0, o.executesAtTurn - state.mission.currentTurn);
        // approx seconds = (remainingTurns * TICK_SECONDS) + (msUntilNextTick / 1000)
        const totalMs = Math.max(0, (remainingTurns - 1) * TICK_SECONDS * 1000 + msUntilNextTick);
        newMap[o.id] = Math.ceil(totalMs / 1000);
      }
      setPendingSecs(newMap);
    };
    tick();
    const id = setInterval(tick, 1000);
    return () => clearInterval(id);
  }, [state?.mission?.updatedAt, state?.mission?.inBlackout, pendingOrders]);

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
          CENTRO DE ORDENS (v1.1)
        </Text>

        {/* Comm delay info */}
        <View style={[styles.delayBar, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <MaterialCommunityIcons name="radio-tower" size={12} color={colors.warning} />
          <Text style={[styles.delayText, { color: colors.warning }]}>
            ATRASO DE SINAL: ~{commDelay * TICK_SECONDS}s
          </Text>
          <Text style={[styles.delaySol, { color: colors.mutedForeground }]}>
            MISSÃO: {formatMissionElapsed(currentSol, currentPhase)}
          </Text>
        </View>

        {activeAlerts.length > 0 && (
          <View style={[styles.alertBanner, { backgroundColor: colors.destructive + "18", borderColor: colors.destructive + "88" }]}>
            <Text style={[styles.alertBannerTitle, { color: colors.destructive }]}>
              ALERTAS ATIVOS — AÇÃO NECESSÁRIA
            </Text>
            {activeAlerts.slice(0, 3).map((ev) => {
              const orderDef = ORDER_TYPES.find((o) => o.type === EVENT_ORDER_TYPES[ev.eventName]);
              return (
                <View key={ev.id} style={styles.alertBannerRow}>
                  <MaterialCommunityIcons name="alert-circle" size={10} color={colors.destructive} />
                  <Text style={[styles.alertBannerText, { color: colors.destructive }]}>
                    {ev.eventName.toUpperCase()}
                  </Text>
                  <MaterialCommunityIcons name="arrow-right" size={10} color={colors.warning} />
                  <Text style={[styles.alertBannerOrder, { color: colors.warning }]}>
                    {orderDef?.name ?? "—"}
                  </Text>
                </View>
              );
            })}
          </View>
        )}

        <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
          <Text style={[styles.panelLabel, { color: colors.mutedForeground }]}>
            TIPO DE ORDEM
          </Text>
          <View style={styles.ordersGrid}>
            {ORDER_TYPES.map((order) => {
              const isSelected = selectedType === order.type;
              const isHighlighted = !isSelected && highlightedTypes.has(order.type);
              return (
                <TouchableOpacity
                  key={order.type}
                  style={[
                    styles.orderCard,
                    {
                      backgroundColor: isSelected
                        ? colors.primary + "22"
                        : isHighlighted
                        ? colors.warning + "18"
                        : colors.secondary,
                      borderColor: isSelected
                        ? colors.primary
                        : isHighlighted
                        ? colors.warning
                        : colors.border,
                    },
                  ]}
                  onPress={() => {
                    playClick();
                    setSelectedType(isSelected ? null : order.type);
                    setSelectedCrew(null);
                    // Manual pick is not tied to any checklist/event item.
                    setSelectedChecklistId(null);
                    setSelectedEventId(null);
                    Haptics.selectionAsync();
                  }}
                  activeOpacity={0.7}
                >
                  <MaterialCommunityIcons
                    name={order.icon}
                    size={20}
                    color={isSelected ? colors.primary : isHighlighted ? colors.warning : colors.mutedForeground}
                  />
                  <Text
                    style={[
                      styles.orderCardText,
                      { color: isSelected ? colors.primary : isHighlighted ? colors.warning : colors.foreground },
                    ]}
                  >
                    {order.name}
                  </Text>
                </TouchableOpacity>
              );
            })}
          </View>
        </View>

        {selectedOrderDef && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.accent }]}>
            <View style={styles.detailHeader}>
              <MaterialCommunityIcons name={selectedOrderDef.icon} size={16} color={colors.accent} />
              <Text style={[styles.detailTitle, { color: colors.accent }]}>
                {selectedOrderDef.name}
              </Text>
            </View>
            <Text style={[styles.detailBody, { color: colors.foreground }]}>
              {selectedOrderDef.details}
            </Text>
            <View style={[styles.detailDivider, { backgroundColor: colors.border }]} />
            <View style={styles.detailRow}>
              <Text style={[styles.detailRowLabel, { color: colors.mutedForeground }]}>
                RESOLVE
              </Text>
              <Text style={[styles.detailRowValue, { color: colors.foreground }]}>
                {selectedOrderDef.resolves}
              </Text>
            </View>
            <View style={styles.detailRow}>
              <Text style={[styles.detailRowLabel, { color: colors.mutedForeground }]}>
                CHEGA EM
              </Text>
              <Text style={[styles.detailRowValue, { color: colors.warning }]}>
                ~{commDelay * TICK_SECONDS}s (executa em {formatMissionElapsed(currentSol + commDelay, currentPhase)})
              </Text>
            </View>
          </View>
        )}

        {selectedOrderDef?.crew && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
            <Text style={[styles.panelLabel, { color: colors.mutedForeground }]}>
              TRIPULANTE ALVO
            </Text>
            <View style={styles.crewRow}>
              {crew.map((c) => {
                const isBusy = !!c.currentTaskId;
                return (
                  <TouchableOpacity
                    key={c.crewId}
                    disabled={isBusy}
                    style={[
                      styles.crewChip,
                      {
                        backgroundColor: selectedCrew === c.crewId ? colors.accent + "22" : isBusy ? colors.background : colors.secondary,
                        borderColor: selectedCrew === c.crewId ? colors.accent : isBusy ? colors.destructive + "44" : colors.border,
                        opacity: isBusy ? 0.6 : 1,
                      },
                    ]}
                    onPress={() => {
                      setSelectedCrew(selectedCrew === c.crewId ? null : c.crewId);
                      Haptics.selectionAsync();
                    }}
                  >
                    <Text
                      style={[
                        styles.crewChipText,
                        { color: selectedCrew === c.crewId ? colors.accent : isBusy ? colors.destructive : colors.foreground },
                      ]}
                    >
                      {c.crewName.split(" ").pop()} {isBusy ? "(OCUPADO)" : ""}
                    </Text>
                  </TouchableOpacity>
                );
              })}
            </View>
          </View>
        )}

        {selectedType && (
          <Animated.View
            style={[
              styles.transmitContainer,
              {
                borderColor: transmitting
                  ? colors.destructive
                  : success
                  ? colors.primary
                  : colors.primary,
              },
            ]}
          >
            <TouchableOpacity
              style={[
                styles.transmitButton,
                {
                  backgroundColor: success
                    ? colors.primary + "33"
                    : transmitting
                    ? colors.destructive + "22"
                    : colors.primary + "22",
                },
              ]}
              onPress={() => { playClick(); handleTransmit(); }}
              disabled={transmitting}
              activeOpacity={0.8}
            >
              {transmitting ? (
                <View style={styles.transmitRow}>
                  <ActivityIndicator size="small" color={colors.destructive} />
                  <Text style={[styles.transmitText, { color: colors.destructive }]}>
                    TRANSMITINDO...
                  </Text>
                </View>
              ) : success ? (
                <View style={styles.transmitRow}>
                  <MaterialCommunityIcons name="check-circle" size={16} color={colors.primary} />
                  <Text style={[styles.transmitText, { color: colors.primary }]}>
                    TRANSMITIDO!
                  </Text>
                </View>
              ) : (
                <Text style={[styles.transmitText, { color: colors.primary }]}>
                  TRANSMITIR ORDEM
                </Text>
              )}
            </TouchableOpacity>
          </Animated.View>
        )}

        {pendingOrders.length > 0 && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
            <Text style={[styles.panelLabel, { color: colors.mutedForeground }]}>
              ORDENS EM TRÂNSITO ({pendingOrders.length})
            </Text>
            {pendingOrders.map((o) => (
              <View
                key={o.id}
                style={[styles.orderRow, { borderColor: colors.border }]}
              >
                <View style={styles.orderRowLeft}>
                  <Text style={[styles.orderRowName, { color: colors.accent }]}>
                    {o.orderName}
                  </Text>
                  <Text style={[styles.orderRowMeta, { color: colors.mutedForeground }]}>
                    Executa em {formatMissionElapsed(o.executesAtTurn, currentPhase)}
                  </Text>
                </View>
                <View style={[styles.solsChip, { backgroundColor: colors.accent + "22", borderColor: colors.accent }]}>
                  <Text style={[styles.solsChipText, { color: colors.accent }]}>
                    {pendingSecs[o.id] !== undefined ? `${pendingSecs[o.id]}s` : `~${o.turnsUntilExecution * TICK_SECONDS}s`}
                  </Text>
                </View>
              </View>
            ))}
          </View>
        )}

        {executingOrders.length > 0 && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.warning + "66" }]}>
            <Text style={[styles.panelLabel, { color: colors.warning }]}>
              EM EXECUÇÃO ({executingOrders.length})
            </Text>
            {executingOrders.map((o) => {
              const crewMember = crew.find((c) => c.crewId === o.targetCrewId);
              return (
                <View
                  key={o.id}
                  style={[styles.orderRow, { borderColor: colors.warning + "44" }]}
                >
                  <View style={styles.orderRowLeft}>
                    <Text style={[styles.orderRowName, { color: colors.warning }]}>
                      {o.orderName}
                    </Text>
                    {crewMember ? (
                      <Text style={[styles.orderRowMeta, { color: colors.mutedForeground }]}>
                        {crewMember.crewName.split(" ").pop()} — tarefa em andamento
                      </Text>
                    ) : null}
                  </View>
                  <MaterialCommunityIcons name="progress-clock" size={16} color={colors.warning} />
                </View>
              );
            })}
          </View>
        )}

        {completedOrders.length > 0 && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.border }]}>
            <Text style={[styles.panelLabel, { color: colors.mutedForeground }]}>
              ORDENS CONCLUÍDAS
            </Text>
            {completedOrders.map((o) => (
              <View
                key={o.id}
                style={[styles.orderRow, { borderColor: colors.border + "44" }]}
              >
                <View style={styles.orderRowLeft}>
                  <Text style={[styles.orderRowName, { color: colors.mutedForeground }]}>
                    {o.orderName}
                  </Text>
                  {o.resultText ? (
                    <Text style={[styles.orderRowMeta, { color: colors.secondaryForeground }]}>
                      {o.resultText}
                    </Text>
                  ) : null}
                </View>
                <MaterialCommunityIcons name="check" size={16} color={colors.primary} />
              </View>
            ))}
          </View>
        )}

        {failedOrders.length > 0 && (
          <View style={[styles.panel, { backgroundColor: colors.card, borderColor: colors.destructive + "66" }]}>
            <Text style={[styles.panelLabel, { color: colors.destructive }]}>
              ORDENS FALHAS
            </Text>
            {failedOrders.map((o) => (
              <View
                key={o.id}
                style={[styles.orderRow, { borderColor: colors.destructive + "44" }]}
              >
                <View style={styles.orderRowLeft}>
                  <Text style={[styles.orderRowName, { color: colors.destructive }]}>
                    {o.orderName}
                  </Text>
                  {o.resultText ? (
                    <Text style={[styles.orderRowMeta, { color: colors.secondaryForeground }]}>
                      {o.resultText}
                    </Text>
                  ) : null}
                </View>
                <MaterialCommunityIcons name="alert-circle" size={16} color={colors.destructive} />
              </View>
            ))}
          </View>
        )}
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
  alertBanner: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
    gap: 6,
  },
  alertBannerTitle: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    marginBottom: 2,
  },
  alertBannerRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 5,
  },
  alertBannerText: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    flex: 1,
  },
  alertBannerOrder: {
    fontSize: 9,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  delayBar: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 8,
    paddingHorizontal: 12,
  },
  delayText: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    flex: 1,
  },
  delaySol: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  panel: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 10,
  },
  panelLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  ordersGrid: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
  },
  orderCard: {
    width: "30%",
    minWidth: 90,
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
    alignItems: "center",
    gap: 4,
  },
  orderCardText: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    textAlign: "center",
  },
  crewRow: {
    flexDirection: "row",
    flexWrap: "wrap",
    gap: 8,
  },
  crewChip: {
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 6,
    paddingHorizontal: 10,
  },
  crewChipText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  transmitContainer: {
    borderWidth: 2,
    borderRadius: 4,
    overflow: "hidden",
  },
  transmitButton: {
    paddingVertical: 16,
    alignItems: "center",
    justifyContent: "center",
  },
  transmitRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  transmitText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
  },
  orderRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    borderBottomWidth: 1,
    paddingBottom: 8,
    gap: 8,
  },
  orderRowLeft: { flex: 1, gap: 2 },
  orderRowName: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  orderRowMeta: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
  },
  solsChip: {
    borderWidth: 1,
    borderRadius: 4,
    paddingHorizontal: 8,
    paddingVertical: 4,
  },
  solsChipText: {
    fontSize: 11,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  detailHeader: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  detailTitle: {
    fontSize: 12,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  detailBody: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 16,
  },
  detailDivider: {
    height: 1,
    opacity: 0.4,
  },
  detailRow: {
    flexDirection: "row",
    gap: 8,
    alignItems: "flex-start",
  },
  detailRowLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1.5,
    width: 70,
  },
  detailRowValue: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
    flex: 1,
    lineHeight: 14,
  },
});

import React, { useState } from "react";
import {
  ActivityIndicator,
  Modal,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import {
  useGetGameState,
  useGetComms,
  getGetGameStateQueryKey,
  getGetCommsQueryKey,
} from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { formatMissionElapsed } from "@/utils/formatTime";
import { useMission } from "@/context/MissionContext";
import type { CrewMember, CommMessage } from "@workspace/api-client-react";

const CREW_ICONS: Record<string, keyof typeof MaterialCommunityIcons.glyphMap> = {
  cmd: "shield-account",
  plt: "airplane",
  eng: "wrench",
  sci: "flask",
  med: "medical-bag",
  geo: "earth",
};

function StatBar({
  label,
  value,
  dangerThreshold,
}: {
  label: string;
  value: number;
  dangerThreshold: number;
}) {
  const colors = useColors();
  const pct = Math.max(0, Math.min(100, value)) / 100;
  const barColor =
    value < dangerThreshold ? colors.destructive :
    value < dangerThreshold * 2 ? colors.warning : colors.primary;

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
  label: { fontSize: 9, fontFamily: "ShareTechMono_400Regular", letterSpacing: 1 },
  value: { fontSize: 10, fontFamily: "ShareTechMono_400Regular" },
  track: { height: 4, borderRadius: 2, overflow: "hidden" },
  fill: { height: "100%", borderRadius: 2 },
});

function CrewModal({
  member,
  lastMessage,
  onClose,
}: {
  member: CrewMember;
  lastMessage: CommMessage | undefined;
  onClose: () => void;
}) {
  const colors = useColors();
  const iconName = CREW_ICONS[member.crewId] ?? "account";
  const isCritical = member.health < 30 || member.morale < 20;

  return (
    <Modal
      visible
      transparent
      animationType="slide"
      onRequestClose={onClose}
    >
      <View style={[modalStyles.overlay, { backgroundColor: colors.background + "ee" }]}>
        <View style={[modalStyles.content, { backgroundColor: colors.card, borderColor: isCritical ? colors.destructive : colors.border }]}>
          <TouchableOpacity style={modalStyles.closeBtn} onPress={onClose}>
            <MaterialCommunityIcons name="close" size={20} color={colors.mutedForeground} />
          </TouchableOpacity>

          <MaterialCommunityIcons
            name={iconName}
            size={48}
            color={isCritical ? colors.destructive : colors.primary}
          />
          <Text style={[modalStyles.name, { color: colors.foreground }]}>
            {member.crewName}
          </Text>
          <Text style={[modalStyles.role, { color: colors.accent }]}>
            {member.role.toUpperCase()}
          </Text>
          <View style={[modalStyles.statusBadge, {
            backgroundColor: member.status === "nominal" ? colors.primary + "22" :
                             member.status === "stressed" ? colors.warning + "22" : colors.destructive + "22",
            borderColor: member.status === "nominal" ? colors.primary :
                        member.status === "stressed" ? colors.warning : colors.destructive,
          }]}>
            <Text style={[modalStyles.statusText, {
              color: member.status === "nominal" ? colors.primary :
                     member.status === "stressed" ? colors.warning : colors.destructive,
            }]}>
              {member.status.toUpperCase()}
            </Text>
          </View>

          {member.currentTaskId && (
            <View style={[modalStyles.taskBadge, { backgroundColor: colors.warning + "22", borderColor: colors.warning }]}>
              <MaterialCommunityIcons name="progress-clock" size={14} color={colors.warning} />
              <Text style={[modalStyles.taskText, { color: colors.warning }]}>
                EM TAREFA: {member.currentTaskId.toUpperCase()}
              </Text>
            </View>
          )}

          <Text style={[modalStyles.personality, { color: colors.secondaryForeground }]}>
            {member.personality}
          </Text>

          <View style={modalStyles.stats}>
            <StatBar label="SAÚDE" value={member.health} dangerThreshold={30} />
            <StatBar label="MORAL" value={member.morale} dangerThreshold={20} />
            <StatBar label="FADIGA" value={100 - member.fatigue} dangerThreshold={20} />
          </View>

          {lastMessage && (
            <View style={[modalStyles.lastMsg, { backgroundColor: colors.secondary, borderColor: "#005533" }]}>
              <Text style={[modalStyles.lastMsgLabel, { color: colors.mutedForeground }]}>
                ÚLTIMA MENSAGEM
              </Text>
              <Text style={[modalStyles.lastMsgText, { color: colors.foreground }]}>
                {lastMessage.message}
              </Text>
            </View>
          )}
        </View>
      </View>
    </Modal>
  );
}

const modalStyles = StyleSheet.create({
  overlay: {
    flex: 1,
    justifyContent: "flex-end",
  },
  content: {
    borderTopWidth: 2,
    borderLeftWidth: 1,
    borderRightWidth: 1,
    borderRadius: 8,
    padding: 24,
    paddingTop: 32,
    alignItems: "center",
    gap: 12,
  },
  closeBtn: {
    position: "absolute",
    top: 16,
    right: 16,
  },
  name: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
    textAlign: "center",
  },
  role: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
  },
  statusBadge: {
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  statusText: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  taskBadge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 10,
    paddingVertical: 4,
    marginBottom: 4,
  },
  taskText: {
    fontSize: 10,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  personality: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 16,
    textAlign: "center",
  },
  stats: {
    width: "100%",
    gap: 8,
  },
  lastMsg: {
    width: "100%",
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
    gap: 4,
  },
  lastMsgLabel: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  lastMsgText: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 16,
  },
});

export default function CrewScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();
  const [selected, setSelected] = useState<CrewMember | null>(null);

  const { data: state, isLoading } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });
  const { data: commsData } = useGetComms(missionId ?? "", {
    query: {
      queryKey: getGetCommsQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 15_000,
    },
  });

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 84 : insets.bottom + 58;

  if (!missionId || isLoading) {
    return (
      <View style={[styles.centered, { backgroundColor: colors.background }]}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  const crew = state?.crew ?? [];
  const messages = commsData?.messages ?? [];
  const currentSol = state?.mission?.currentSol ?? 0;
  const currentPhase = state?.mission?.phase ?? 1;

  const getLastMessage = (crewName: string) => {
    return [...messages]
      .reverse()
      .find((m) => m.isFromCrew && m.sender === crewName);
  };

  return (
    <View style={[styles.container, { backgroundColor: colors.background }]}>
      {selected && (
        <CrewModal
          member={selected}
          lastMessage={getLastMessage(selected.crewName)}
          onClose={() => setSelected(null)}
        />
      )}

      <ScrollView
        contentContainerStyle={[
          styles.scroll,
          { paddingTop: topPad + 8, paddingBottom: bottomPad + 16 },
        ]}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.titleRow}>
          <Text style={[styles.screenTitle, { color: colors.primary }]}>
            STATUS DA TRIPULAÇÃO
          </Text>
          <Text style={[styles.solLabel, { color: colors.mutedForeground }]}>
            {formatMissionElapsed(currentSol, currentPhase)}
          </Text>
        </View>

        {crew.map((member) => {
          const isCritical = member.health < 30 || member.morale < 20;
          const iconName = CREW_ICONS[member.crewId] ?? "account";
          const lastMsg = getLastMessage(member.crewName);

          return (
            <TouchableOpacity
              key={member.id}
              style={[
                styles.card,
                {
                  backgroundColor: colors.card,
                  borderColor: isCritical ? colors.destructive : colors.border,
                },
              ]}
              onPress={() => setSelected(member)}
              activeOpacity={0.8}
            >
              <View style={styles.cardHeader}>
                <View style={styles.cardLeft}>
                  <MaterialCommunityIcons
                    name={iconName}
                    size={28}
                    color={isCritical ? colors.destructive : colors.primary}
                  />
                  <View>
                    <Text style={[styles.name, { color: colors.foreground }]}>
                      {member.crewName}
                    </Text>
                    <Text style={[styles.role, { color: colors.accent }]}>
                      {member.role.toUpperCase()}
                    </Text>
                  </View>
                </View>
                <View style={styles.cardHeaderRight}>
                  {member.currentTaskId && (
                    <MaterialCommunityIcons name="progress-clock" size={14} color={colors.warning} style={{ marginRight: 8 }} />
                  )}
                  <View style={[styles.statusChip, {
                    backgroundColor: member.status === "nominal" ? colors.primary + "22" :
                                    member.status === "stressed" ? colors.warning + "22" : colors.destructive + "22",
                    borderColor: member.status === "nominal" ? colors.primary :
                                member.status === "stressed" ? colors.warning : colors.destructive,
                  }]}>
                    <Text style={[styles.statusText, {
                      color: member.status === "nominal" ? colors.primary :
                            member.status === "stressed" ? colors.warning : colors.destructive,
                    }]}>
                      {member.status.toUpperCase()}
                    </Text>
                  </View>
                </View>
              </View>

              <View style={styles.stats}>
                <StatBar label="SAÚDE" value={member.health} dangerThreshold={30} />
                <StatBar label="MORAL" value={member.morale} dangerThreshold={20} />
                <StatBar label="FADIGA" value={100 - member.fatigue} dangerThreshold={20} />
              </View>

              {lastMsg && (
                <Text
                  style={[styles.lastMsg, { color: colors.mutedForeground }]}
                  numberOfLines={1}
                >
                  "{lastMsg.message}"
                </Text>
              )}

              <View style={styles.tapHint}>
                <MaterialCommunityIcons name="chevron-right" size={14} color={colors.border} />
              </View>
            </TouchableOpacity>
          );
        })}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  centered: { flex: 1, alignItems: "center", justifyContent: "center" },
  scroll: { paddingHorizontal: 16, gap: 10 },
  titleRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
  },
  screenTitle: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
  },
  solLabel: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  card: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 10,
  },
  cardHeader: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  cardLeft: {
    flexDirection: "row",
    alignItems: "center",
    gap: 10,
  },
  cardHeaderRight: {
    flexDirection: "row",
    alignItems: "center",
  },
  name: {
    fontSize: 13,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 1,
  },
  role: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  statusChip: {
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 8,
    paddingVertical: 3,
  },
  statusText: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  stats: { gap: 6 },
  lastMsg: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    fontStyle: "italic",
  },
  tapHint: {
    position: "absolute",
    bottom: 12,
    right: 12,
  },
});

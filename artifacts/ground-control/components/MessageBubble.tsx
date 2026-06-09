import React from "react";
import { StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { router } from "expo-router";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useColors } from "@/hooks/useColors";
import { formatMissionElapsed } from "@/utils/formatTime";
import { EVENT_ORDER_LABELS } from "@/constants/events";
import type { CommMessage } from "@workspace/api-client-react";

export function MessageBubble({
  msg,
  currentSol,
  currentPhase,
  activeEventNames,
}: {
  msg: CommMessage;
  currentSol: number;
  currentPhase: number;
  activeEventNames: string[];
}) {
  const colors = useColors();
  const inTransit = msg.arrivesAtTurn > currentSol;
  const isJPL = msg.sender === "JPL ADVISOR";
  const isPlayer = !msg.isFromCrew && !msg.isAutonomous && !isJPL;

  if (inTransit) {
    return (
      <View style={[styles.bubble, styles.bubbleLeft]}>
        <View style={[styles.msgBox, { backgroundColor: colors.secondary, borderColor: colors.border }]}>
          <View style={styles.inTransitRow}>
            <MaterialCommunityIcons name="timer-sand" size={12} color={colors.mutedForeground} />
            <Text style={[styles.inTransitText, { color: colors.mutedForeground }]}>
              SINAL EM TRÂNSITO — CHEGA EM {formatMissionElapsed(msg.arrivesAtTurn, currentPhase)}
            </Text>
          </View>
        </View>
      </View>
    );
  }

  if (isPlayer) {
    return (
      <View style={[styles.bubble, styles.bubbleRight]}>
        <View style={[styles.msgBox, { backgroundColor: "#001a33", borderColor: "#003366" }]}>
          <Text style={[styles.msgSender, { color: "#3399ff" }]}>
            VOCÊ — {formatMissionElapsed(msg.turnNumber, currentPhase)}
          </Text>
          <Text style={[styles.msgText, { color: "#99ccff" }]}>{msg.message}</Text>
        </View>
      </View>
    );
  }

  if (isJPL) {
    return (
      <View style={[styles.bubble, styles.bubbleLeft]}>
        <View style={[styles.msgBox, { backgroundColor: "#1a1a00", borderColor: "#666600" }]}>
          <View style={styles.senderRow}>
            <Text style={[styles.msgSender, { color: "#ffff00" }]}>
              {msg.sender} — {formatMissionElapsed(msg.turnNumber, currentPhase)}
            </Text>
            <View style={[styles.autoBadge, { backgroundColor: "#444400", borderColor: "#cccc00" }]}>
              <MaterialCommunityIcons name="brain" size={8} color="#ffff00" />
              <Text style={[styles.autoBadgeText, { color: "#ffff00" }]}>INTEL</Text>
            </View>
          </View>
          <Text style={[styles.msgText, { color: "#ffffaa" }]}>{msg.message}</Text>
          <TouchableOpacity
            style={[styles.hintBar, { borderTopColor: "#444400" }]}
            onPress={() => router.push("/(tabs)/advisor")}
            activeOpacity={0.7}
          >
            <MaterialCommunityIcons name="arrow-right-circle-outline" size={10} color="#cccc00" />
            <Text style={[styles.hintText, { color: "#ffff00" }]}>
              Ver análise completa no painel INTEL
            </Text>
          </TouchableOpacity>
        </View>
      </View>
    );
  }

  if (msg.isAutonomous) {
    return (
      <View style={[styles.bubble, styles.bubbleLeft]}>
        <View style={[styles.msgBox, { backgroundColor: "#1a0d00", borderColor: "#663300" }]}>
          <View style={styles.senderRow}>
            <Text style={[styles.msgSender, { color: "#ff8800" }]}>
              {msg.sender} — {formatMissionElapsed(msg.turnNumber, currentPhase)}
            </Text>
            <View style={[styles.autoBadge, { backgroundColor: "#662200", borderColor: "#ff6600" }]}>
              <MaterialCommunityIcons name="lightning-bolt" size={8} color="#ff8800" />
              <Text style={[styles.autoBadgeText, { color: "#ff8800" }]}>AUTO</Text>
            </View>
          </View>
          <Text style={[styles.msgText, { color: "#ffaa55" }]}>{msg.message}</Text>
        </View>
      </View>
    );
  }

  const matchedOrderLabel = activeEventNames
    .map((name) => EVENT_ORDER_LABELS[name])
    .find(Boolean);

  return (
    <View style={[styles.bubble, styles.bubbleLeft]}>
      <View style={[styles.msgBox, { backgroundColor: "#020e09", borderColor: "#005533" }]}>
        <Text style={[styles.msgSender, { color: "#00ff88" }]}>
          {msg.sender} ({msg.senderRole}) — {formatMissionElapsed(msg.turnNumber, currentPhase)}
        </Text>
        <Text style={[styles.msgText, { color: "#c0ffe0" }]}>{msg.message}</Text>
        <TouchableOpacity
          style={[styles.hintBar, { borderTopColor: "#005533" }]}
          onPress={() => router.push("/(tabs)/orders")}
          activeOpacity={0.7}
        >
          <MaterialCommunityIcons name="arrow-right-circle-outline" size={10} color="#00aa66" />
          {matchedOrderLabel ? (
            <Text style={[styles.hintText, { color: "#00ff88" }]}>
              → Envie {matchedOrderLabel} para resolver o alerta ativo
            </Text>
          ) : (
            <Text style={[styles.hintText, { color: "#00aa66" }]}>
              Vá para ORDENS se quiser intervir
            </Text>
          )}
        </TouchableOpacity>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  bubble: {
    marginVertical: 4,
    maxWidth: "85%",
  },
  bubbleLeft: {
    alignSelf: "flex-start",
    paddingRight: 20,
  },
  bubbleRight: {
    alignSelf: "flex-end",
    paddingLeft: 20,
  },
  msgBox: {
    padding: 10,
    borderRadius: 6,
    borderWidth: 1,
    gap: 4,
  },
  msgSender: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  senderRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    gap: 8,
  },
  autoBadge: {
    flexDirection: "row",
    alignItems: "center",
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 4,
    paddingVertical: 1,
    gap: 2,
  },
  autoBadgeText: {
    fontSize: 7,
    fontFamily: "Orbitron_700Bold",
  },
  msgText: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    lineHeight: 16,
  },
  inTransitRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
    paddingVertical: 2,
  },
  inTransitText: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  hintBar: {
    marginTop: 6,
    paddingTop: 6,
    borderTopWidth: 1,
    flexDirection: "row",
    alignItems: "center",
    gap: 6,
  },
  hintText: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
  },
});

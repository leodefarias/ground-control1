import React from "react";
import { StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useColors } from "@/hooks/useColors";
import { EVENT_ORDER_LABELS, EVENT_ORDER_TYPES } from "@/constants/events";

export function EventAlert({
  event,
  secs,
  pendingOrders,
  onRespond,
}: {
  event: any;
  secs: number | undefined;
  pendingOrders: any[];
  onRespond: (resolveType: string | undefined, eventId: string) => void;
}) {
  const colors = useColors();

  const hasDeadline = secs !== undefined;
  const isExpiring = hasDeadline && secs <= 60;
  const deadlineStr = hasDeadline
    ? secs <= 0
      ? "EXPIRADO"
      : secs >= 3600
        ? `${Math.floor(secs / 3600)}h ${String(Math.floor((secs % 3600) / 60)).padStart(2, "0")}m`
        : secs >= 60
          ? `${Math.floor(secs / 60)}m ${String(secs % 60).padStart(2, "0")}s`
          : `${secs}s`
    : null;

  const resolveLabel = EVENT_ORDER_LABELS[event.eventName];
  const resolveType = EVENT_ORDER_TYPES[event.eventName];
  const inTransitOrder = resolveType
    ? pendingOrders.find(
        (o) => o.orderType === resolveType && (!o.targetEventId || o.targetEventId === event.id)
      )
    : undefined;
  const targetedOrder = resolveType
    ? pendingOrders.find((o) => o.targetEventId === event.id)
    : undefined;
  const isInTransit = !!(targetedOrder ?? inTransitOrder);

  if (isInTransit) {
    const order = targetedOrder ?? inTransitOrder!;
    const eta = order.turnsUntilExecution > 0
      ? `~${order.turnsUntilExecution * 8}s`
      : "CHEGANDO...";
    return (
      <View style={[styles.eventAlert, {
        backgroundColor: colors.warning + "11",
        borderColor: colors.warning,
        borderStyle: "dashed",
      }]}>
        <MaterialCommunityIcons name="timer-sand" size={16} color={colors.warning} />
        <View style={styles.eventContent}>
          <Text style={[styles.eventTitle, { color: colors.warning }]}>
            {event.eventName.toUpperCase()}
          </Text>
          <Text style={[styles.eventSolution, { color: colors.warning }]}>
            EM TRÂNSITO — ETA: {eta}
          </Text>
        </View>
        <Text style={[styles.respondBtn, { color: colors.warning, borderColor: colors.warning + "66" }]}>
          AGUARDANDO
        </Text>
      </View>
    );
  }

  const alertColor = isExpiring ? colors.warning : colors.destructive;
  return (
    <View style={[styles.eventAlert, { backgroundColor: alertColor + "22", borderColor: alertColor }]}>
      <MaterialCommunityIcons name="alert" size={16} color={alertColor} />
      <View style={styles.eventContent}>
        <View style={styles.eventTitleRow}>
          <Text style={[styles.eventTitle, { color: alertColor }]}>
            {event.eventName.toUpperCase()}
          </Text>
          {deadlineStr && (
            <View style={[styles.deadlineBadge, { borderColor: alertColor + "88" }]}>
              <MaterialCommunityIcons name="timer-alert" size={9} color={alertColor} />
              <Text style={[styles.deadlineText, { color: alertColor }]}>
                {deadlineStr}
              </Text>
            </View>
          )}
        </View>
        <Text style={[styles.eventDesc, { color: colors.destructiveForeground + "aa" }]}>
          {event.description}
        </Text>
        {resolveLabel && (
          <Text style={[styles.eventSolution, { color: alertColor }]}>
            → Solução: envie {resolveLabel}
          </Text>
        )}
      </View>
      <TouchableOpacity onPress={() => onRespond(resolveType, event.id)}>
        <Text style={[styles.respondBtn, { color: alertColor, borderColor: alertColor }]}>
          RESPONDER
        </Text>
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  eventAlert: {
    flexDirection: "row",
    alignItems: "center",
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 10,
    marginBottom: 8,
  },
  eventContent: { flex: 1, gap: 2 },
  eventTitleRow: { flexDirection: "row", alignItems: "center", gap: 6 },
  eventTitle: {
    fontSize: 11,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 2,
  },
  eventDesc: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 0.5,
    lineHeight: 13,
  },
  eventSolution: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    marginTop: 2,
  },
  respondBtn: {
    fontSize: 9,
    fontFamily: "Orbitron_700Bold",
    borderWidth: 1,
    borderRadius: 3,
    paddingHorizontal: 6,
    paddingVertical: 4,
  },
  deadlineBadge: {
    flexDirection: "row",
    alignItems: "center",
    gap: 3,
    borderWidth: 1,
    borderRadius: 3,
    paddingHorizontal: 4,
    paddingVertical: 1,
  },
  deadlineText: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
  },
});

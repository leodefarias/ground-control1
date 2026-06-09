import React, { useEffect, useMemo, useRef } from "react";
import {
  ActivityIndicator,
  FlatList,
  Platform,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from "react-native";
import { router, useFocusEffect } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useQueryClient } from "@tanstack/react-query";
import {
  useGetComms,
  useGetGameState,
  getGetCommsQueryKey,
  getGetGameStateQueryKey,
} from "@workspace/api-client-react";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import type { CommMessage } from "@workspace/api-client-react";
import { EVENT_ORDER_LABELS } from "@/constants/events";
import { formatMissionElapsed } from "@/utils/formatTime";
import { useTutorialHints } from "@/hooks/useTutorialHints";
import { BlackoutDivider } from "@/components/BlackoutDivider";
import { MessageBubble } from "@/components/MessageBubble";

type FeedItem =
  | { kind: "msg"; msg: CommMessage }
  | { kind: "divider"; startSol: number; endSol: number; id: string };

function buildFeedItems(messages: CommMessage[]): FeedItem[] {
  const sorted = [...messages].sort((a, b) => a.turnNumber - b.turnNumber);
  const items: FeedItem[] = [];

  for (let i = 0; i < sorted.length; i++) {
    const msg = sorted[i];
    const prev = sorted[i - 1];
    if (prev && msg.turnNumber - prev.turnNumber > 3) {
      items.push({
        kind: "divider",
        startSol: prev.turnNumber + 1,
        endSol: msg.turnNumber - 1,
        id: `div-${prev.id}-${msg.id}`,
      });
    }
    items.push({ kind: "msg", msg });
  }

  // Chronological order (oldest first, newest last). Rendered in a non-inverted
  // FlatList that auto-scrolls to the end — avoids the iOS `inverted` dim bug.
  return items;
}

export default function CommsScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();
  const queryClient = useQueryClient();

  const { data: commsData, isLoading } = useGetComms(missionId ?? "", {
    query: {
      queryKey: getGetCommsQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });
  const { data: stateData } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });

  useFocusEffect(
    React.useCallback(() => {
      if (missionId) {
        void queryClient.invalidateQueries({ queryKey: getGetGameStateQueryKey(missionId) }).catch(() => {});
        void queryClient.invalidateQueries({ queryKey: getGetCommsQueryKey(missionId) }).catch(() => {});
      }
    }, [missionId, queryClient])
  );

  const topPad = Platform.OS === "web" ? 67 : insets.top;
  const bottomPad = Platform.OS === "web" ? 84 : insets.bottom + 58;
  const currentTurn = stateData?.mission.currentTurn ?? 0;
  const currentSol = stateData?.mission.currentSol ?? 0;
  const currentPhase = stateData?.mission.phase ?? 1;
  const messages = commsData?.messages ?? [];
  const unread = commsData?.unreadCount ?? 0;
  const activeEventNames = (stateData?.activeEvents ?? [])
    .filter((e) => e.severity !== "positive")
    .map((e) => e.eventName);

  const pendingOrders = stateData?.pendingOrders ?? [];
  const resources = stateData?.resources ?? [];
  const crew = stateData?.crew ?? [];

  const tutorialHints = useTutorialHints({
    hasActiveEvent: activeEventNames.length > 0,
    hasPendingOrder: pendingOrders.length > 0,
    hasLowResource: resources.some((r) => r.maxValue > 0 && r.currentValue / r.maxValue < 0.3),
    hasCrewAtRisk: crew.some((c) => c.health < 30 || c.morale < 20),
    currentTurn: currentSol,
  });

  const allMessages = useMemo(() => {
    const syntheticIds = new Set(tutorialHints.map((h) => h.id));
    const filtered = messages.filter((m) => !syntheticIds.has(m.id));
    return [...filtered, ...(tutorialHints as unknown as typeof messages)];
  }, [messages, tutorialHints]);

  const feedItems = buildFeedItems(allMessages);
  const listRef = useRef<FlatList>(null);

  if (!missionId || isLoading) {
    return (
      <View style={[styles.centered, { backgroundColor: colors.background }]}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  return (
    <View style={[styles.container, { backgroundColor: colors.background }]}>
      <View
        style={[
          styles.header,
          {
            backgroundColor: colors.card,
            borderBottomColor: colors.border,
            paddingTop: topPad + 8,
          },
        ]}
      >
        <View style={styles.headerRow}>
          <Text style={[styles.headerTitle, { color: colors.primary }]}>
            COMUNICAÇÕES
          </Text>
          {unread > 0 && (
            <View style={[styles.unreadBadge, { backgroundColor: colors.accent }]}>
              <Text style={[styles.unreadText, { color: colors.accentForeground }]}>
                {unread}
              </Text>
            </View>
          )}
        </View>
        <Text style={[styles.headerSub, { color: colors.mutedForeground }]}>
          {allMessages.length} MENSAGEM(NS) — {formatMissionElapsed(currentSol, currentPhase)}
        </Text>
      </View>

      {feedItems.length === 0 ? (
        <View style={styles.empty}>
          <MaterialCommunityIcons name="radio-tower" size={32} color={colors.border} />
          <Text style={[styles.emptyText, { color: colors.mutedForeground }]}>
            NENHUMA MENSAGEM RECEBIDA
          </Text>
          <Text style={[styles.emptyHint, { color: colors.border }]}>
            As mensagens da tripulação aparecerão aqui.
          </Text>
        </View>
      ) : (
        <FlatList
          ref={listRef}
          data={feedItems}
          keyExtractor={(item) =>
            item.kind === "msg" ? item.msg.id : item.id
          }
          onContentSizeChange={() => listRef.current?.scrollToEnd({ animated: false })}
          style={{ backgroundColor: colors.background }}
          contentContainerStyle={[
            styles.list,
            { paddingTop: 12, paddingBottom: bottomPad + 8 },
          ]}
          renderItem={({ item }) => {
            if (item.kind === "divider") {
              return (
                <BlackoutDivider
                  startSol={item.startSol}
                  endSol={item.endSol}
                  phase={currentPhase}
                />
              );
            }
            return (
              <MessageBubble
                msg={item.msg}
                currentSol={currentTurn}
                currentPhase={currentPhase}
                activeEventNames={activeEventNames}
              />
            );
          }}
          showsVerticalScrollIndicator={false}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1 },
  centered: { flex: 1, alignItems: "center", justifyContent: "center" },
  header: {
    paddingHorizontal: 16,
    paddingBottom: 12,
    borderBottomWidth: 1,
    gap: 2,
  },
  headerRow: {
    flexDirection: "row",
    alignItems: "center",
    gap: 8,
  },
  headerTitle: {
    fontSize: 16,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
  },
  headerSub: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  unreadBadge: {
    minWidth: 18,
    height: 18,
    borderRadius: 9,
    alignItems: "center",
    justifyContent: "center",
    paddingHorizontal: 4,
  },
  unreadText: {
    fontSize: 10,
    fontFamily: "Orbitron_700Bold",
  },
  empty: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    gap: 12,
  },
  emptyText: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  emptyHint: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  list: {
    paddingHorizontal: 12,
    gap: 6,
  },
});

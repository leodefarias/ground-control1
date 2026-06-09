import React from "react";
import { StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useColors } from "@/hooks/useColors";
import type { ChecklistItem, Order } from "@workspace/api-client-react";

interface ChecklistProps {
  items: ChecklistItem[];
  orders?: Order[];
  onSelectItem?: (item: ChecklistItem) => void;
}

export function Checklist({ items, orders = [], onSelectItem }: ChecklistProps) {
  const colors = useColors();

  if (!items || items.length === 0) return null;

  return (
    <View style={[styles.container, { backgroundColor: colors.card, borderColor: colors.border }]}>
      <Text style={[styles.title, { color: colors.accent }]}>PLANO DE VOO SEMANAL</Text>
      <View style={styles.list}>
        {items.map((item) => {
          const linkedOrder = orders.find((order) => order.targetChecklistId === item.id);
          // assignedCrewId is set by the engine once the order begins executing,
          // at which point it has left the pending list — so lock on it too,
          // otherwise the item becomes re-tappable mid-execution.
          const isLocked = item.isCompleted || Boolean(linkedOrder) || Boolean(item.assignedCrewId);
          const statusText = item.isCompleted
            ? "CONCLUÍDO"
            : linkedOrder?.status === "pending"
            ? "EM TRÂNSITO"
            : linkedOrder?.status === "executing"
            ? `EM EXECUÇÃO: ${(item.assignedCrewId ?? linkedOrder.targetCrewId ?? "").toUpperCase()}`
            : item.assignedCrewId
            ? `EM EXECUÇÃO: ${item.assignedCrewId.toUpperCase()}`
            : null;

          return (
            <TouchableOpacity
              key={item.id}
              style={styles.item}
              disabled={isLocked || !onSelectItem}
              onPress={() => onSelectItem?.(item)}
              activeOpacity={0.7}
            >
              <MaterialCommunityIcons
                name={item.isCompleted ? "checkbox-marked-outline" : "checkbox-blank-outline"}
                size={18}
                color={item.isCompleted ? colors.primary : colors.mutedForeground}
              />
              <View style={styles.itemTextContent}>
                <Text style={[
                  styles.itemName,
                  { color: item.isCompleted ? colors.mutedForeground : colors.foreground }
                ]}>
                  {item.taskName}
                </Text>
                {statusText && (
                  <Text style={[styles.assigned, { color: colors.accent }]}>
                    {statusText}
                  </Text>
                )}
              </View>
            </TouchableOpacity>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    borderWidth: 1,
    borderRadius: 4,
    padding: 12,
    gap: 8,
  },
  title: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  list: {
    gap: 6,
  },
  item: {
    flexDirection: "row",
    alignItems: "flex-start",
    gap: 8,
  },
  itemTextContent: {
    flex: 1,
  },
  itemName: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  assigned: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
    marginTop: 2,
  },
});

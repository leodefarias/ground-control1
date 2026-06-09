import React from "react";
import { StyleSheet, Text, View } from "react-native";
import { useColors } from "@/hooks/useColors";

export function ResourceGauge({
  label,
  value,
  max,
}: {
  label: string;
  value: number;
  max: number;
}) {
  const colors = useColors();
  const pct = Math.max(0, Math.min(1, value / max));
  const barColor =
    pct < 0.2 ? colors.destructive : pct < 0.4 ? colors.warning : colors.primary;

  return (
    <View style={[gaugeStyles.container, { backgroundColor: colors.card, borderColor: colors.border }]}>
      <Text style={[gaugeStyles.label, { color: colors.mutedForeground }]}>
        {label}
      </Text>
      <Text style={[gaugeStyles.value, { color: barColor }]}>
        {Math.round(value)}/{Math.round(max)}
      </Text>
      <View style={[gaugeStyles.track, { backgroundColor: colors.background }]}>
        <View
          style={[gaugeStyles.fill, { width: `${pct * 100}%` as any, backgroundColor: barColor }]}
        />
      </View>
    </View>
  );
}

const gaugeStyles = StyleSheet.create({
  container: {
    flex: 1,
    minWidth: "47%",
    maxWidth: "48%",
    borderWidth: 1,
    borderRadius: 4,
    padding: 10,
    gap: 4,
  },
  label: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  value: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 1,
  },
  track: {
    height: 4,
    borderRadius: 2,
    overflow: "hidden",
  },
  fill: {
    height: "100%",
    borderRadius: 2,
  },
});

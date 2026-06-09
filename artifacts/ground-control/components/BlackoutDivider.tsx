import React from "react";
import { StyleSheet, Text, View } from "react-native";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { formatMissionElapsed } from "@/utils/formatTime";

export function BlackoutDivider({ startSol, endSol, phase }: { startSol: number; endSol: number; phase: number }) {
  return (
    <View style={[divStyles.container, { borderColor: "#660000" }]}>
      <View style={[divStyles.line, { backgroundColor: "#440000" }]} />
      <View style={[divStyles.badge, { backgroundColor: "#1a0000", borderColor: "#660000" }]}>
        <MaterialCommunityIcons name="weather-lightning" size={12} color="#ff3333" />
        <Text style={[divStyles.text, { color: "#ff3333" }]}>
          BLACKOUT — {formatMissionElapsed(startSol, phase)} → {formatMissionElapsed(endSol, phase)}
        </Text>
        <MaterialCommunityIcons name="weather-lightning" size={12} color="#ff3333" />
      </View>
      <View style={[divStyles.line, { backgroundColor: "#440000" }]} />
    </View>
  );
}

const divStyles = StyleSheet.create({
  container: {
    flexDirection: "row",
    alignItems: "center",
    marginVertical: 6,
    gap: 8,
  },
  line: {
    flex: 1,
    height: 1,
  },
  badge: {
    flexDirection: "row",
    alignItems: "center",
    borderWidth: 1,
    borderRadius: 2,
    paddingHorizontal: 8,
    paddingVertical: 4,
    gap: 6,
  },
  text: {
    fontSize: 8,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
});

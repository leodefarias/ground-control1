import React, { useEffect, useRef } from "react";
import { Animated, Modal, StyleSheet, Text, View } from "react-native";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useColors } from "@/hooks/useColors";

const RESOURCE_LABELS: Record<string, string> = {
  fuel: "COMBUSTÍVEL",
  oxygen: "OXIGÊNIO",
  food: "ALIMENTOS",
  water: "ÁGUA",
  power: "ENERGIA",
  med_supplies: "MED. SUPRIMENTOS",
  morale_items: "ITENS MORAL",
};

export function BlackoutOverlay({
  visible,
  endsAt,
  currentSol,
  resources,
  crew,
}: {
  visible: boolean;
  endsAt: number | null;
  currentSol: number;
  resources: Array<{ resourceKey: string; currentValue: number; maxValue: number }>;
  crew: Array<{ crewId: string; crewName: string; health: number; morale: number; status: string }>;
}) {
  const colors = useColors();
  const pulseAnim = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    if (visible) {
      const pulse = () => {
        Animated.sequence([
          Animated.timing(pulseAnim, {
            toValue: 1,
            duration: 1500,
            useNativeDriver: true,
          }),
          Animated.timing(pulseAnim, {
            toValue: 0,
            duration: 1500,
            useNativeDriver: true,
          }),
        ]).start(pulse);
      };
      pulse();
    }
  }, [visible, pulseAnim]);

  const solsRemaining = endsAt != null ? Math.max(0, endsAt - currentSol) : 0;

  const bgColor = pulseAnim.interpolate({
    inputRange: [0, 1],
    outputRange: ["#0d0000", "#1a0000"],
  });

  return (
    <Modal visible={visible} transparent animationType="fade" statusBarTranslucent>
      <Animated.View style={[blackoutStyles.container, { backgroundColor: bgColor }]}>
        <View style={blackoutStyles.content}>
          <MaterialCommunityIcons name="weather-lightning" size={48} color="#ff3333" />
          <Text style={blackoutStyles.title}>TEMPESTADE SOLAR</Text>
          <Text style={blackoutStyles.subtitle}>BLACKOUT DE COMUNICAÇÃO</Text>
          <Text style={blackoutStyles.allLost}>TODOS OS SINAIS PERDIDOS</Text>
          <Text style={blackoutStyles.turns}>
            {solsRemaining > 0 ? `${solsRemaining} TICK(S) RESTANTE(S)` : "RESTAURANDO..."}
          </Text>
          <Text style={blackoutStyles.noControl}>VOCÊ NÃO TEM CONTROLE</Text>

          <View style={blackoutStyles.divider} />
          <Text style={blackoutStyles.sectionLabel}>ÚLTIMO STATUS — RECURSOS</Text>
          {resources.slice(0, 4).map((r) => (
            <View key={r.resourceKey} style={blackoutStyles.row}>
              <Text style={blackoutStyles.rowLabel}>
                {RESOURCE_LABELS[r.resourceKey] ?? r.resourceKey}
              </Text>
              <Text style={blackoutStyles.rowValue}>
                {Math.round(r.currentValue)}
              </Text>
            </View>
          ))}

          <View style={blackoutStyles.divider} />
          <Text style={blackoutStyles.sectionLabel}>ÚLTIMO STATUS — TRIPULAÇÃO</Text>
          {crew.map((c) => (
            <View key={c.crewId} style={blackoutStyles.row}>
              <Text style={blackoutStyles.rowLabel}>{c.crewName.split(" ").pop()}</Text>
              <Text
                style={[
                  blackoutStyles.rowValue,
                  { color: c.health < 30 ? "#ff3333" : "#aa3333" },
                ]}
              >
                {Math.round(c.health)}% SAL
              </Text>
            </View>
          ))}
        </View>
      </Animated.View>
    </Modal>
  );
}

const blackoutStyles = StyleSheet.create({
  container: { flex: 1, justifyContent: "center", alignItems: "center" },
  content: { alignItems: "center", padding: 32, gap: 10 },
  title: {
    fontSize: 24,
    fontFamily: "Orbitron_700Bold",
    color: "#ff3333",
    letterSpacing: 3,
    textAlign: "center",
  },
  subtitle: {
    fontSize: 12,
    fontFamily: "ShareTechMono_400Regular",
    color: "#ff6666",
    letterSpacing: 2,
    textAlign: "center",
  },
  allLost: {
    fontSize: 14,
    fontFamily: "ShareTechMono_400Regular",
    color: "#ff4444",
    letterSpacing: 3,
    marginTop: 8,
  },
  turns: {
    fontSize: 20,
    fontFamily: "Orbitron_700Bold",
    color: "#ff8800",
    letterSpacing: 2,
  },
  noControl: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    color: "#661111",
    letterSpacing: 3,
    marginTop: 8,
  },
  divider: {
    width: 200,
    height: 1,
    backgroundColor: "#330000",
    marginVertical: 8,
  },
  sectionLabel: {
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    color: "#882222",
    letterSpacing: 2,
    alignSelf: "flex-start",
  },
  row: {
    flexDirection: "row",
    justifyContent: "space-between",
    width: 220,
  },
  rowLabel: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    color: "#882222",
    letterSpacing: 1,
  },
  rowValue: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    color: "#aa3333",
    letterSpacing: 1,
  },
});

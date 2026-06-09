import React from "react";
import { ActivityIndicator, Modal, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { MaterialCommunityIcons } from "@expo/vector-icons";
import { useColors } from "@/hooks/useColors";

export function PauseOverlay({
  visible,
  onResume,
  busy,
}: {
  visible: boolean;
  onResume: () => void;
  busy?: boolean;
}) {
  const colors = useColors();

  return (
    <Modal visible={visible} transparent animationType="fade" statusBarTranslucent>
      <View style={[styles.container, { backgroundColor: colors.background + "ee" }]}>
        <View style={styles.content}>
          <MaterialCommunityIcons name="pause-circle" size={56} color={colors.warning} />
          <Text style={[styles.title, { color: colors.warning }]}>MISSÃO PAUSADA</Text>
          <Text style={[styles.subtitle, { color: colors.mutedForeground }]}>
            O TEMPO DA MISSÃO ESTÁ CONGELADO
          </Text>

          <TouchableOpacity
            style={[styles.resumeButton, { borderColor: colors.primary, backgroundColor: colors.primary + "22" }]}
            onPress={onResume}
            disabled={busy}
            activeOpacity={0.8}
          >
            {busy ? (
              <ActivityIndicator size="small" color={colors.primary} />
            ) : (
              <View style={styles.resumeRow}>
                <MaterialCommunityIcons name="play-circle" size={18} color={colors.primary} />
                <Text style={[styles.resumeText, { color: colors.primary }]}>RETOMAR</Text>
              </View>
            )}
          </TouchableOpacity>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, justifyContent: "center", alignItems: "center" },
  content: { alignItems: "center", padding: 32, gap: 12 },
  title: {
    fontSize: 22,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
    textAlign: "center",
  },
  subtitle: {
    fontSize: 10,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
    textAlign: "center",
  },
  resumeButton: {
    marginTop: 12,
    borderWidth: 1,
    borderRadius: 4,
    paddingVertical: 14,
    paddingHorizontal: 40,
    alignItems: "center",
    justifyContent: "center",
  },
  resumeRow: { flexDirection: "row", alignItems: "center", gap: 8 },
  resumeText: {
    fontSize: 14,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 3,
  },
});

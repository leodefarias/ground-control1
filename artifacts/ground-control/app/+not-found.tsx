import { Link, Stack } from "expo-router";
import { StyleSheet, Text, View } from "react-native";
import { useColors } from "@/hooks/useColors";

export default function NotFoundScreen() {
  const colors = useColors();

  return (
    <>
      <Stack.Screen options={{ title: "Não Encontrado" }} />
      <View style={[styles.container, { backgroundColor: colors.background }]}>
        <Text style={[styles.title, { color: colors.foreground, fontFamily: "Orbitron_700Bold" }]}>
          TELA NÃO ENCONTRADA
        </Text>
        <Text style={[styles.message, { color: colors.mutedForeground, fontFamily: "ShareTechMono_400Regular" }]}>
          Esta rota não existe na missão ARES I.
        </Text>
        <Link href="/" style={styles.link}>
          <Text style={[styles.linkText, { color: colors.primary, fontFamily: "ShareTechMono_400Regular" }]}>
            Voltar ao início
          </Text>
        </Link>
      </View>
    </>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
    padding: 20,
    gap: 16,
  },
  title: {
    fontSize: 18,
    letterSpacing: 3,
    textAlign: "center",
  },
  message: {
    fontSize: 13,
    letterSpacing: 1,
    textAlign: "center",
  },
  link: {
    marginTop: 8,
    paddingVertical: 12,
  },
  linkText: {
    fontSize: 12,
    letterSpacing: 2,
  },
});

import {
  Orbitron_400Regular,
  Orbitron_700Bold,
  useFonts as useOrbitron,
} from "@expo-google-fonts/orbitron";
import {
  ShareTechMono_400Regular,
  useFonts as useShareTechMono,
} from "@expo-google-fonts/share-tech-mono";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { router, Stack, usePathname } from "expo-router";
import * as SplashScreen from "expo-splash-screen";
import React, { useEffect } from "react";
import { GestureHandlerRootView } from "react-native-gesture-handler";
import { KeyboardProvider } from "react-native-keyboard-controller";
import { SafeAreaProvider } from "react-native-safe-area-context";
import AsyncStorage from "@react-native-async-storage/async-storage";
import {
  setBaseUrl,
  setAuthTokenGetter,
  useGetGameState,
  getGetGameStateQueryKey,
} from "@workspace/api-client-react";

import { ErrorBoundary } from "@/components/ErrorBoundary";
import { MissionProvider, useMission } from "@/context/MissionContext";
import { SoundProvider } from "@/context/SoundContext";

const apiUrl =
  process.env.EXPO_PUBLIC_API_URL ??
  (process.env.EXPO_PUBLIC_DOMAIN
    ? `https://${process.env.EXPO_PUBLIC_DOMAIN}`
    : "http://localhost:8080");
setBaseUrl(apiUrl);

// Anexa o JWT do jogador (guardado no login/início da missão) como Bearer em toda
// requisição autenticada à API (slide 13).
setAuthTokenGetter(() => AsyncStorage.getItem("authToken"));

SplashScreen.preventAutoHideAsync();

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      staleTime: 5000,
    },
  },
});

function GameOverWatcher() {
  const { missionId } = useMission();
  const pathname = usePathname();
  const { data: state } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });

  useEffect(() => {
    if (!state?.gameOver) return;
    if (pathname?.startsWith("/game-over")) return;
    router.replace({
      pathname: "/game-over",
      params: { reason: state.gameOverReason ?? "" },
    });
  }, [state?.gameOver, state?.gameOverReason, pathname]);

  return null;
}

function RootLayoutNav() {
  return (
    <>
      <GameOverWatcher />
      <Stack screenOptions={{ headerShown: false }}>
        <Stack.Screen name="index" options={{ headerShown: false }} />
        <Stack.Screen name="briefing" options={{ headerShown: false }} />
        <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
        <Stack.Screen name="game-over" options={{ headerShown: false }} />
      </Stack>
    </>
  );
}

export default function RootLayout() {
  const [orbitronLoaded, orbitronError] = useOrbitron({
    Orbitron_400Regular,
    Orbitron_700Bold,
  });
  const [monoLoaded, monoError] = useShareTechMono({
    ShareTechMono_400Regular,
  });

  const fontsLoaded = orbitronLoaded && monoLoaded;
  const fontError = orbitronError || monoError;

  useEffect(() => {
    if (fontsLoaded || fontError) {
      SplashScreen.hideAsync();
    }
  }, [fontsLoaded, fontError]);

  if (!fontsLoaded && !fontError) return null;

  return (
    <SafeAreaProvider>
      <ErrorBoundary>
        <QueryClientProvider client={queryClient}>
          <MissionProvider>
            <SoundProvider>
              <GestureHandlerRootView style={{ flex: 1 }}>
                <KeyboardProvider>
                  <RootLayoutNav />
                </KeyboardProvider>
              </GestureHandlerRootView>
            </SoundProvider>
          </MissionProvider>
        </QueryClientProvider>
      </ErrorBoundary>
    </SafeAreaProvider>
  );
}

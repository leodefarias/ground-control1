import { BlurView } from "expo-blur";
import { isLiquidGlassAvailable } from "expo-glass-effect";
import { Tabs } from "expo-router";
import { Icon, Label, NativeTabs } from "expo-router/unstable-native-tabs";
import { SymbolView } from "expo-symbols";
import { Ionicons, MaterialCommunityIcons } from "@expo/vector-icons";
import React from "react";
import { Platform, StyleSheet, View, useColorScheme } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";
import { useGetGameState, getGetGameStateQueryKey } from "@workspace/api-client-react";

function NativeTabLayout() {
  return (
    <NativeTabs>
      <NativeTabs.Trigger name="index">
        <Icon sf={{ default: "house", selected: "house.fill" }} />
        <Label>Missão</Label>
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="journey">
        <Icon sf={{ default: "globe", selected: "globe.fill" }} />
        <Label>Rota</Label>
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="orders">
        <Icon sf={{ default: "paperplane", selected: "paperplane.fill" }} />
        <Label>Ordens</Label>
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="comms">
        <Icon sf={{ default: "message", selected: "message.fill" }} />
        <Label>Comms</Label>
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="crew">
        <Icon sf={{ default: "person.2", selected: "person.2.fill" }} />
        <Label>Equipe</Label>
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="advisor">
        <Icon sf={{ default: "brain.head.profile", selected: "brain.head.profile" }} />
        <Label>Intel</Label>
      </NativeTabs.Trigger>
    </NativeTabs>
  );
}

function ClassicTabLayout() {
  const colors = useColors();
  const colorScheme = useColorScheme();
  const isDark = colorScheme === "dark";
  const isIOS = Platform.OS === "ios";
  const isWeb = Platform.OS === "web";
  const safeAreaInsets = useSafeAreaInsets();

  const { missionId } = useMission();
  const { data: state } = useGetGameState(missionId ?? "", {
    query: {
      queryKey: getGetGameStateQueryKey(missionId ?? ""),
      enabled: !!missionId,
      refetchInterval: 10_000,
    },
  });

  const hasActiveEvent = (state?.activeEvents ?? []).some((e) => e.severity !== "positive");
  const unreadComms = state?.unreadCommsCount ?? 0;
  const hasCrewAtRisk = (state?.crew ?? []).some((c) => c.health < 30 || c.morale < 20);

  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.mutedForeground,
        tabBarStyle: {
          position: "absolute",
          backgroundColor: isIOS ? "transparent" : colors.card,
          borderTopWidth: 1,
          borderTopColor: colors.border,
          elevation: 0,
          paddingBottom: safeAreaInsets.bottom,
          ...(isWeb ? { height: 84 } : {}),
        },
        tabBarBackground: () =>
          isIOS ? (
            <BlurView
              intensity={80}
              tint="dark"
              style={StyleSheet.absoluteFill}
            />
          ) : isWeb ? (
            <View
              style={[StyleSheet.absoluteFill, { backgroundColor: colors.card }]}
            />
          ) : null,
        tabBarLabelStyle: {
          fontSize: 8,
          fontFamily: "ShareTechMono_400Regular",
          letterSpacing: 0.5,
        },
      }}
    >
      <Tabs.Screen
        name="index"
        options={{
          title: "MISSÃO",
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="house.fill" tintColor={color} size={size} />
            ) : (
              <Ionicons name="home" size={size} color={color} />
            ),
        }}
      />
      <Tabs.Screen
        name="journey"
        options={{
          title: "ROTA",
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="globe" tintColor={color} size={size} />
            ) : (
              <MaterialCommunityIcons name="earth" size={size} color={color} />
            ),
        }}
      />
      <Tabs.Screen
        name="orders"
        options={{
          title: "ORDENS",
          tabBarBadge: hasActiveEvent ? "" : undefined,
          tabBarBadgeStyle: { backgroundColor: colors.destructive, minWidth: 8, height: 8, borderRadius: 4 },
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="paperplane.fill" tintColor={color} size={size} />
            ) : (
              <Ionicons name="send" size={size} color={color} />
            ),
        }}
      />
      <Tabs.Screen
        name="comms"
        options={{
          title: "COMMS",
          tabBarBadge: unreadComms > 0 ? unreadComms : undefined,
          tabBarBadgeStyle: { backgroundColor: colors.accent },
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="message.fill" tintColor={color} size={size} />
            ) : (
              <Ionicons name="chatbubbles" size={size} color={color} />
            ),
        }}
      />
      <Tabs.Screen
        name="crew"
        options={{
          title: "EQUIPE",
          tabBarBadge: hasCrewAtRisk ? "" : undefined,
          tabBarBadgeStyle: { backgroundColor: colors.warning, minWidth: 8, height: 8, borderRadius: 4 },
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="person.2.fill" tintColor={color} size={size} />
            ) : (
              <Ionicons name="people" size={size} color={color} />
            ),
        }}
      />
      <Tabs.Screen
        name="advisor"
        options={{
          title: "INTEL",
          tabBarIcon: ({ color, size }) =>
            isIOS ? (
              <SymbolView name="brain" tintColor={color} size={size} />
            ) : (
              <MaterialCommunityIcons name="brain" size={size} color={color} />
            ),
        }}
      />
    </Tabs>
  );
}

export default function TabLayout() {
  if (isLiquidGlassAvailable()) {
    return <NativeTabLayout />;
  }
  return <ClassicTabLayout />;
}

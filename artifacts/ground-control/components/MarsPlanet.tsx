import React, { useEffect, useRef } from "react";
import { Animated, View } from "react-native";

export function MarsPlanet({ size = 30, arrived = false }: { size?: number; arrived?: boolean }) {
  const ring1 = useRef(new Animated.Value(0)).current;
  const ring2 = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    const makeLoop = (val: Animated.Value, delay: number) =>
      Animated.loop(
        Animated.sequence([
          Animated.delay(delay),
          Animated.timing(val, { toValue: 1, duration: 1600, useNativeDriver: true }),
          Animated.timing(val, { toValue: 0, duration: 0, useNativeDriver: true }),
        ])
      );
    const a1 = makeLoop(ring1, 0);
    const a2 = makeLoop(ring2, 800);
    a1.start();
    a2.start();
    return () => {
      a1.stop();
      a2.stop();
    };
  }, [ring1, ring2]);

  const ringColor = arrived ? "#00ff88" : "#00ccff";
  const planetColor = arrived ? "#d45a2a" : "#b84a22";
  const craterColor = arrived ? "rgba(0,0,0,0.18)" : "rgba(0,0,0,0.15)";

  const makeRingStyle = (val: Animated.Value) => ({
    opacity: val.interpolate({ inputRange: [0, 0.4, 1], outputRange: [0, 0.55, 0] }),
    transform: [{ scale: val.interpolate({ inputRange: [0, 1], outputRange: [1, 2.4] }) }],
  });

  return (
    <View style={{ width: size, height: size, alignItems: "center", justifyContent: "center" }}>
      <Animated.View style={[{
        position: "absolute",
        width: size, height: size,
        borderRadius: size / 2,
        borderWidth: 1.5,
        borderColor: ringColor,
      }, makeRingStyle(ring1)]} />
      <Animated.View style={[{
        position: "absolute",
        width: size, height: size,
        borderRadius: size / 2,
        borderWidth: 1.5,
        borderColor: ringColor,
      }, makeRingStyle(ring2)]} />
      <View style={{
        width: size, height: size,
        borderRadius: size / 2,
        backgroundColor: planetColor,
        overflow: "hidden",
      }}>
        <View style={{
          position: "absolute",
          top: size * 0.22, left: size * 0.12,
          width: size * 0.32, height: size * 0.11,
          borderRadius: 99, backgroundColor: craterColor,
        }} />
        <View style={{
          position: "absolute",
          top: size * 0.52, left: size * 0.45,
          width: size * 0.22, height: size * 0.08,
          borderRadius: 99, backgroundColor: craterColor,
        }} />
        <View style={{
          position: "absolute",
          top: size * 0.38, left: size * 0.2,
          width: size * 0.15, height: size * 0.07,
          borderRadius: 99, backgroundColor: "rgba(255,255,255,0.06)",
        }} />
      </View>
    </View>
  );
}

import React, { useEffect, useRef } from "react";
import {
  Animated,
  Dimensions,
  Platform,
  StyleSheet,
  Text,
  View,
} from "react-native";
import { router } from "expo-router";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import { useColors } from "@/hooks/useColors";
import { useMission } from "@/context/MissionContext";

const { width, height } = Dimensions.get("window");
const TITLE_TOP = "GROUND".split("");
const TITLE_BOT = "CONTROL".split("");
const TITLE_CHARS = [...TITLE_TOP, " ", ...TITLE_BOT];
const NUM_STARS = 80;

interface Star {
  x: number;
  y: number;
  size: number;
  opacity: Animated.Value;
  translateX: Animated.Value;
  translateY: Animated.Value;
  driftRange: number;
  animDuration: number;
}

function StarField() {
  const stars = useRef<Star[]>(
    Array.from({ length: NUM_STARS }, () => ({
      x: Math.random() * width,
      y: Math.random() * height,
      size: Math.random() * 2.5 + 0.5,
      opacity: new Animated.Value(Math.random() * 0.5 + 0.1),
      translateX: new Animated.Value(0),
      translateY: new Animated.Value(0),
      driftRange: Math.random() * 6 + 2,
      animDuration: 3000 + Math.random() * 5000,
    }))
  ).current;

  useEffect(() => {
    stars.forEach((star) => {
      const twinkle = () => {
        Animated.sequence([
          Animated.timing(star.opacity, {
            toValue: Math.random() * 0.5 + 0.1,
            duration: star.animDuration * 0.6,
            useNativeDriver: false,
          }),
          Animated.timing(star.opacity, {
            toValue: Math.random() * 0.2,
            duration: star.animDuration * 0.4,
            useNativeDriver: false,
          }),
        ]).start(twinkle);
      };
      twinkle();

      const drift = () => {
        const dx = (Math.random() - 0.5) * star.driftRange * 2;
        const dy = (Math.random() - 0.5) * star.driftRange * 2;
        const dur = star.animDuration * 1.5;
        Animated.sequence([
          Animated.parallel([
            Animated.timing(star.translateX, {
              toValue: dx,
              duration: dur,
              useNativeDriver: false,
            }),
            Animated.timing(star.translateY, {
              toValue: dy,
              duration: dur,
              useNativeDriver: false,
            }),
          ]),
          Animated.parallel([
            Animated.timing(star.translateX, {
              toValue: 0,
              duration: dur,
              useNativeDriver: false,
            }),
            Animated.timing(star.translateY, {
              toValue: 0,
              duration: dur,
              useNativeDriver: false,
            }),
          ]),
        ]).start(drift);
      };
      drift();
    });
  }, [stars]);

  return (
    <View style={StyleSheet.absoluteFill} pointerEvents="none">
      {stars.map((star, i) => (
        <Animated.View
          key={i}
          style={{
            position: "absolute",
            left: star.x,
            top: star.y,
            width: star.size,
            height: star.size,
            borderRadius: star.size / 2,
            backgroundColor: "#a0d0ff",
            opacity: star.opacity,
            transform: [
              { translateX: star.translateX },
              { translateY: star.translateY },
            ],
          }}
        />
      ))}
    </View>
  );
}

export default function SplashScreen() {
  const colors = useColors();
  const insets = useSafeAreaInsets();
  const { missionId } = useMission();

  const letterAnims = useRef(
    TITLE_CHARS.map(() => new Animated.Value(0))
  ).current;
  const subtitleAnim = useRef(new Animated.Value(0)).current;
  const cursorAnim = useRef(new Animated.Value(1)).current;

  useEffect(() => {
    const letterSeq = TITLE_CHARS.map((_, i) =>
      Animated.timing(letterAnims[i], {
        toValue: 1,
        duration: 150,
        delay: 600 + i * 120,
        useNativeDriver: false,
      })
    );

    Animated.parallel([
      ...letterSeq,
      Animated.timing(subtitleAnim, {
        toValue: 1,
        duration: 600,
        delay: 600 + TITLE_CHARS.length * 120 + 200,
        useNativeDriver: false,
      }),
    ]).start();

    const blinkCursor = () => {
      Animated.sequence([
        Animated.timing(cursorAnim, {
          toValue: 0,
          duration: 500,
          useNativeDriver: false,
        }),
        Animated.timing(cursorAnim, {
          toValue: 1,
          duration: 500,
          useNativeDriver: false,
        }),
      ]).start(blinkCursor);
    };
    blinkCursor();

    const timer = setTimeout(() => {
      if (missionId) {
        router.replace("/(tabs)");
      } else {
        router.replace("/briefing");
      }
    }, 4500);

    return () => clearTimeout(timer);
  }, [missionId]);

  const topPad = Platform.OS === "web" ? 67 : insets.top;

  return (
    <View
      style={[
        styles.container,
        { backgroundColor: colors.background, paddingTop: topPad + 20 },
      ]}
    >
      <StarField />

      <View style={styles.content}>
        <View style={styles.titleRow}>
          {TITLE_TOP.map((char, i) => (
            <Animated.Text
              key={`g${i}`}
              style={[
                styles.titleChar,
                { color: colors.primary, opacity: letterAnims[i] },
              ]}
            >
              {char}
            </Animated.Text>
          ))}
        </View>
        <View style={styles.titleRow}>
          {TITLE_BOT.map((char, i) => {
            const idx = TITLE_TOP.length + 1 + i;
            return (
              <Animated.Text
                key={`c${i}`}
                style={[
                  styles.titleChar,
                  { color: colors.foreground, opacity: letterAnims[idx] },
                ]}
              >
                {char}
              </Animated.Text>
            );
          })}
        </View>

        <Animated.Text
          style={[
            styles.subtitle,
            { color: colors.mutedForeground, opacity: subtitleAnim },
          ]}
        >
          JPL MARS MISSION DIRECTOR
        </Animated.Text>

        <View style={styles.statusRow}>
          <Text style={[styles.statusText, { color: colors.accent }]}>
            STATUS DA MISSÃO: INICIALIZANDO...
          </Text>
          <Animated.Text
            style={[styles.cursor, { color: colors.primary, opacity: cursorAnim }]}
          >
            |
          </Animated.Text>
        </View>
      </View>

      <Text style={[styles.footer, { color: colors.border }]}>
        ARES I — FIAP GLOBAL SOLUTION 2026
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: "center",
    alignItems: "center",
  },
  content: {
    alignItems: "center",
    gap: 12,
  },
  titleRow: {
    flexDirection: "row",
  },
  titleChar: {
    fontSize: 36,
    fontFamily: "Orbitron_700Bold",
    letterSpacing: 4,
  },
  subtitle: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 3,
    marginTop: 8,
  },
  statusRow: {
    flexDirection: "row",
    alignItems: "center",
    marginTop: 24,
  },
  statusText: {
    fontSize: 11,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
  cursor: {
    fontSize: 14,
    fontFamily: "ShareTechMono_400Regular",
    marginLeft: 2,
  },
  footer: {
    position: "absolute",
    bottom: 30,
    fontSize: 9,
    fontFamily: "ShareTechMono_400Regular",
    letterSpacing: 2,
  },
});

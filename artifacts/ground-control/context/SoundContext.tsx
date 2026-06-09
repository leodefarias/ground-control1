import { Audio } from "expo-av";
import React, { createContext, useContext, useEffect, useRef } from "react";
import { usePathname } from "expo-router";

interface SoundCtx {
  playClick: () => void;
}

const SoundContext = createContext<SoundCtx>({ playClick: () => {} });

export function useSoundContext() {
  return useContext(SoundContext);
}

export function SoundProvider({ children }: { children: React.ReactNode }) {
  const clickRef = useRef<Audio.Sound | null>(null);
  const musicRef = useRef<Audio.Sound | null>(null);
  const musicPlayingRef = useRef(false);
  const pathname = usePathname();

  // Load click sound once
  useEffect(() => {
    Audio.Sound.createAsync(
      require("../assets/sounds/click.wav"),
      { volume: 0.5 }
    ).then(({ sound }) => {
      clickRef.current = sound;
    }).catch(() => {});

    return () => {
      clickRef.current?.unloadAsync().catch(() => {});
      musicRef.current?.unloadAsync().catch(() => {});
    };
  }, []);

  // Load ambient music once
  useEffect(() => {
    Audio.setAudioModeAsync({ playsInSilentModeIOS: false }).catch(() => {});
    Audio.Sound.createAsync(
      require("../assets/sounds/ambient-loop.wav"),
      { isLooping: true, volume: 0.12, shouldPlay: false }
    ).then(({ sound }) => {
      musicRef.current = sound;
    }).catch(() => {});
  }, []);

  // Start/stop music based on current route
  useEffect(() => {
    const onMission = pathname?.startsWith("/(tabs)") || pathname === "/";
    if (onMission && !musicPlayingRef.current) {
      musicRef.current?.playAsync().catch(() => {});
      musicPlayingRef.current = true;
    } else if (!onMission && musicPlayingRef.current) {
      musicRef.current?.pauseAsync().catch(() => {});
      musicPlayingRef.current = false;
    }
  }, [pathname]);

  const playClick = () => {
    clickRef.current?.setPositionAsync(0)
      .then(() => clickRef.current?.playAsync())
      .catch(() => {});
  };

  return (
    <SoundContext.Provider value={{ playClick }}>
      {children}
    </SoundContext.Provider>
  );
}

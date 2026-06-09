import { Audio } from "expo-av";
import { useEffect, useRef } from "react";

type SoundName = "orderSent" | "commsIncoming" | "tickAdvance";

const SOURCES: Record<SoundName, number> = {
  orderSent:     require("../assets/sounds/order-sent.wav"),
  commsIncoming: require("../assets/sounds/comms-incoming.wav"),
  tickAdvance:   require("../assets/sounds/tick-advance.wav"),
};

export function useSounds() {
  const loaded = useRef<Partial<Record<SoundName, Audio.Sound>>>({});

  useEffect(() => {
    let mounted = true;

    const load = async () => {
      await Audio.setAudioModeAsync({ playsInSilentModeIOS: false });
      for (const [name, src] of Object.entries(SOURCES) as [SoundName, number][]) {
        try {
          const { sound } = await Audio.Sound.createAsync(src, { volume: 0.6 });
          if (mounted) loaded.current[name] = sound;
        } catch {}
      }
    };

    load();

    return () => {
      mounted = false;
      for (const s of Object.values(loaded.current)) {
        s?.unloadAsync().catch(() => {});
      }
      loaded.current = {};
    };
  }, []);

  const play = async (name: SoundName) => {
    try {
      const s = loaded.current[name];
      if (!s) return;
      await s.setPositionAsync(0);
      await s.playAsync();
    } catch {}
  };

  return { play };
}

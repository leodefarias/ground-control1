import AsyncStorage from "@react-native-async-storage/async-storage";
import React, {
  createContext,
  useContext,
  useState,
  useEffect,
  type ReactNode,
} from "react";

interface MissionContextType {
  missionId: string | null;
  playerName: string | null;
  setMission: (id: string, name: string, token?: string) => void;
  clearMission: () => void;
}

const MissionContext = createContext<MissionContextType>({
  missionId: null,
  playerName: null,
  setMission: () => {},
  clearMission: () => {},
});

export function MissionProvider({ children }: { children: ReactNode }) {
  const [missionId, setMissionId] = useState<string | null>(null);
  const [playerName, setPlayerName] = useState<string | null>(null);

  useEffect(() => {
    AsyncStorage.multiGet(["missionId", "playerName"]).then((pairs) => {
      const id = pairs[0][1];
      const name = pairs[1][1];
      if (id) setMissionId(id);
      if (name) setPlayerName(name);
    });
  }, []);

  const setMission = (id: string, name: string, token?: string) => {
    setMissionId(id);
    setPlayerName(name);
    const pairs: [string, string][] = [
      ["missionId", id],
      ["playerName", name],
    ];
    // JWT do jogador, usado como Bearer pelo api-client (setAuthTokenGetter).
    if (token) pairs.push(["authToken", token]);
    AsyncStorage.multiSet(pairs);
  };

  const clearMission = () => {
    setMissionId(null);
    setPlayerName(null);
    AsyncStorage.multiRemove(["missionId", "playerName", "authToken"]);
  };

  return (
    <MissionContext.Provider value={{ missionId, playerName, setMission, clearMission }}>
      {children}
    </MissionContext.Provider>
  );
}

export const useMission = () => useContext(MissionContext);

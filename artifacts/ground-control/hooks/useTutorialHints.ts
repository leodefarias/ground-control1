import AsyncStorage from "@react-native-async-storage/async-storage";
import { useEffect, useRef, useState } from "react";

const STORAGE_KEY = "gc_tutorial_v1";

type HintKey = "first_event" | "first_order" | "low_resource" | "crew_at_risk";

const HINT_MESSAGES: Record<HintKey, { sender: string; message: string }> = {
  first_event: {
    sender: "SYS-JPL — ALERTA OPERACIONAL",
    message:
      "Evento detectado na nave. Acesse a aba ORDENS, selecione o tipo de ordem indicado abaixo do alerta e transmita. Lembre-se: a ordem chegará à tripulação após o atraso de sinal atual — quanto antes você transmite, mais cedo ela executa.",
  },
  first_order: {
    sender: "SYS-JPL — CONFIRMAÇÃO DE TRANSMISSÃO",
    message:
      "Ordem recebida e em trânsito. O alerta continuará visível até que a ordem chegue e seja executada pela tripulação — isso é normal. Acompanhe o status de entrega no painel ORDENS EM TRÂNSITO.",
  },
  low_resource: {
    sender: "SYS-JPL — RECURSO EM NÍVEL CRÍTICO",
    message:
      "Recurso abaixo de 30% — nível operacional crítico. Se chegar a zero, as consequências são imediatas e permanentes. Considere transmitir RACIONAMENTO para reduzir consumo, ou REPARO se a causa for falha de sistema.",
  },
  crew_at_risk: {
    sender: "SYS-JPL — STATUS DE TRIPULANTE: CRÍTICO",
    message:
      "Tripulante em estado crítico. Acesse a aba EQUIPE para identificar o membro afetado, transmita VER. MÉDICA com esse tripulante como alvo para problemas físicos, ou ELEVAR MORAL para crises psicológicas.",
  },
};

export type TutorialHintMessage = {
  id: string;
  turnNumber: number;
  sender: string;
  senderRole: string;
  message: string;
  isFromCrew: false;
  isAutonomous: true;
  arrivesAtTurn: number;
  isRead: boolean;
};

type TriggerState = {
  hasActiveEvent: boolean;
  hasPendingOrder: boolean;
  hasLowResource: boolean;
  hasCrewAtRisk: boolean;
  currentTurn: number;
};

export function useTutorialHints(triggers: TriggerState): TutorialHintMessage[] {
  const [loaded, setLoaded] = useState(false);
  const seenRef = useRef<Partial<Record<HintKey, boolean>>>({});
  const [hints, setHints] = useState<TutorialHintMessage[]>([]);

  useEffect(() => {
    AsyncStorage.getItem(STORAGE_KEY).then((val) => {
      if (val) {
        try { seenRef.current = JSON.parse(val); } catch {}
      }
      setLoaded(true);
    }).catch(() => setLoaded(true));
  }, []);

  useEffect(() => {
    if (!loaded) return;

    const toShow: HintKey[] = [];
    if (triggers.hasActiveEvent && !seenRef.current.first_event) toShow.push("first_event");
    if (triggers.hasPendingOrder && !seenRef.current.first_order) toShow.push("first_order");
    if (triggers.hasLowResource && !seenRef.current.low_resource) toShow.push("low_resource");
    if (triggers.hasCrewAtRisk && !seenRef.current.crew_at_risk) toShow.push("crew_at_risk");

    if (toShow.length === 0) return;

    const newHints: TutorialHintMessage[] = toShow.map((key) => ({
      id: `tutorial-${key}`,
      turnNumber: triggers.currentTurn,
      sender: HINT_MESSAGES[key].sender,
      senderRole: "Sistema",
      message: HINT_MESSAGES[key].message,
      isFromCrew: false as const,
      isAutonomous: true as const,
      arrivesAtTurn: 0,
      isRead: true,
    }));

    toShow.forEach((key) => { seenRef.current[key] = true; });
    AsyncStorage.setItem(STORAGE_KEY, JSON.stringify(seenRef.current)).catch(() => {});

    setHints((prev) => {
      const existingIds = new Set(prev.map((h) => h.id));
      const added = newHints.filter((h) => !existingIds.has(h.id));
      return added.length > 0 ? [...prev, ...added] : prev;
    });
  }, [
    loaded,
    triggers.hasActiveEvent,
    triggers.hasPendingOrder,
    triggers.hasLowResource,
    triggers.hasCrewAtRisk,
  ]);

  return hints;
}

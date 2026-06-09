export const EVENT_ORDER_TYPES: Record<string, string> = {
  "Falha de Equipamento":       "repair",
  "Vazamento de Oxigênio":      "repair",
  "Brecha no Casco":            "repair",
  "Impacto de Micrometeoritos": "repair",
  "Emergência Médica":          "med_check",
  "Crise Psicológica":          "boost_morale",
  "Deriva Psicológica":         "boost_morale",
  "Surto de Energia":           "power_save",
  "Anomalia de Navegação":      "nav_correct",
  "Tempestade Solar":           "emergency",
};

export const EVENT_ORDER_LABELS: Record<string, string> = {
  "Falha de Equipamento":       "REPARO",
  "Vazamento de Oxigênio":      "REPARO",
  "Brecha no Casco":            "REPARO",
  "Impacto de Micrometeoritos": "REPARO",
  "Emergência Médica":          "VER. MÉDICA",
  "Crise Psicológica":          "ELEVAR MORAL",
  "Deriva Psicológica":         "ELEVAR MORAL",
  "Surto de Energia":           "ECONOMIA",
  "Anomalia de Navegação":      "CORREÇÃO NAV",
  "Tempestade Solar":           "EMERGÊNCIA",
};

export const RESOURCE_LABELS: Record<string, string> = {
  fuel: "COMBUSTÍVEL",
  oxygen: "OXIGÊNIO",
  food: "ALIMENTOS",
  water: "ÁGUA",
  power: "ENERGIA",
  med_supplies: "MED. SUPRIMENTOS",
  morale_items: "ITENS MORAL",
  spare_parts: "PEÇAS",
  medkits: "MEDKITS",
};

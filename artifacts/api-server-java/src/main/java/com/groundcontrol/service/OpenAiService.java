package com.groundcontrol.service;

import com.groundcontrol.config.OpenAiProperties;
import com.groundcontrol.constants.CrewDefinition;
import com.groundcontrol.constants.GameConstants;
import com.groundcontrol.model.ChecklistItem;
import com.groundcontrol.model.CrewMember;
import com.groundcontrol.model.Mission;
import com.groundcontrol.model.MissionEvent;
import com.groundcontrol.model.ShipResource;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OpenAiService {

    private static final Logger log = LoggerFactory.getLogger(OpenAiService.class);
    private static final String OPENAI_URL = "https://api.openai.com/v1/chat/completions";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final OpenAiProperties props;

    public OpenAiService(OpenAiProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.create();
    }

    // -------------------------------------------------------------------------
    // Inner classes
    // -------------------------------------------------------------------------

    public static class AdvisorAnalysis {

        @JsonProperty("situacao_geral")
        private String situacaoGeral;

        private String avaliacao;

        private List<Priority> prioridades;

        @JsonProperty("risco_missao")
        private double riscoMissao;

        @JsonProperty("distancia_terra")
        private String distanciaTerra;

        @JsonProperty("tempo_sinal")
        private String tempoSinal;

        @JsonProperty("nota_cientifica")
        private String notaCientifica;

        public static class Priority {
            private String urgencia;
            private String acao;
            private String motivo;

            public String getUrgencia() { return urgencia; }
            public void setUrgencia(String urgencia) { this.urgencia = urgencia; }

            public String getAcao() { return acao; }
            public void setAcao(String acao) { this.acao = acao; }

            public String getMotivo() { return motivo; }
            public void setMotivo(String motivo) { this.motivo = motivo; }
        }

        public String getSituacaoGeral() { return situacaoGeral; }
        public void setSituacaoGeral(String situacaoGeral) { this.situacaoGeral = situacaoGeral; }

        public String getAvaliacao() { return avaliacao; }
        public void setAvaliacao(String avaliacao) { this.avaliacao = avaliacao; }

        public List<Priority> getPrioridades() { return prioridades; }
        public void setPrioridades(List<Priority> prioridades) { this.prioridades = prioridades; }

        public double getRiscoMissao() { return riscoMissao; }
        public void setRiscoMissao(double riscoMissao) { this.riscoMissao = riscoMissao; }

        public String getDistanciaTerra() { return distanciaTerra; }
        public void setDistanciaTerra(String distanciaTerra) { this.distanciaTerra = distanciaTerra; }

        public String getTempoSinal() { return tempoSinal; }
        public void setTempoSinal(String tempoSinal) { this.tempoSinal = tempoSinal; }

        public String getNotaCientifica() { return notaCientifica; }
        public void setNotaCientifica(String notaCientifica) { this.notaCientifica = notaCientifica; }
    }

    // -------------------------------------------------------------------------
    // Core OpenAI helper
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private String callOpenAi(String systemPrompt, String userContent, int maxTokens, boolean jsonMode) {
        if (!props.isConfigured()) {
            throw new RuntimeException("OPENAI_API_KEY not configured");
        }

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "gpt-4o");
        requestBody.put("max_tokens", maxTokens);

        List<Map<String, String>> messages = new ArrayList<>();

        Map<String, String> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content", systemPrompt);
        messages.add(systemMsg);

        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", userContent);
        messages.add(userMsg);

        requestBody.put("messages", messages);

        if (jsonMode) {
            Map<String, String> responseFormat = new HashMap<>();
            responseFormat.put("type", "json_object");
            requestBody.put("response_format", responseFormat);
        }

        String responseBody = restClient.post()
                .uri(OPENAI_URL)
                .header("Authorization", "Bearer " + props.getApiKey())
                .header("Content-Type", "application/json")
                .body(requestBody)
                .retrieve()
                .body(String.class);

        try {
            Map<String, Object> response = objectMapper.readValue(responseBody, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
            Map<String, Object> firstChoice = choices.get(0);
            Map<String, Object> message = (Map<String, Object>) firstChoice.get("message");
            return (String) message.get("content");
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse OpenAI response: " + e.getMessage(), e);
        }
    }

    // -------------------------------------------------------------------------
    // Method 1: generateAdvisorAnalysis
    // -------------------------------------------------------------------------

    public AdvisorAnalysis generateAdvisorAnalysis(
            Mission mission,
            String phaseName,
            double signalMinutes,
            List<CrewMember> crew,
            List<ShipResource> resources,
            List<MissionEvent> activeEvents,
            List<ChecklistItem> checklists) {

        try {
            Map<String, Object> context = new HashMap<>();
            context.put("turno", mission.getCurrentTurn());
            context.put("sol", mission.getCurrentSol());
            context.put("dia_missao", mission.getMissionDay());
            context.put("fase", phaseName);
            context.put("distancia_km", Math.round(mission.getDistanceKm()));
            context.put("score", mission.getScore());
            context.put("em_blackout", mission.isInBlackout());

            List<Map<String, Object>> tripulacao = new ArrayList<>();
            for (CrewMember c : crew) {
                Map<String, Object> member = new HashMap<>();
                member.put("nome", c.getCrewName());
                member.put("funcao", c.getRole());
                member.put("saude", Math.round(c.getHealth()));
                member.put("morale", Math.round(c.getMorale()));
                member.put("fadiga", Math.round(c.getFatigue()));
                member.put("status", c.getStatus());
                member.put("tarefa_atual", c.getCurrentTaskId() != null ? c.getCurrentTaskId() : "Ocioso");
                tripulacao.add(member);
            }
            context.put("tripulacao", tripulacao);

            List<Map<String, Object>> recursosList = new ArrayList<>();
            for (ShipResource r : resources) {
                Map<String, Object> res = new HashMap<>();
                res.put("chave", r.getResourceKey());
                res.put("atual", Math.round(r.getCurrentValue() * 10.0) / 10.0);
                res.put("max", r.getMaxValue());
                res.put("percentual", Math.round((r.getCurrentValue() / r.getMaxValue()) * 100));
                recursosList.add(res);
            }
            context.put("recursos", recursosList);

            List<Map<String, Object>> eventosList = new ArrayList<>();
            for (MissionEvent e : activeEvents) {
                Map<String, Object> ev = new HashMap<>();
                ev.put("nome", e.getEventName());
                ev.put("severidade", e.getSeverity());
                ev.put("descricao", e.getDescription());
                eventosList.add(ev);
            }
            context.put("eventos_ativos", eventosList);

            List<Map<String, Object>> checklistList = new ArrayList<>();
            for (ChecklistItem t : checklists) {
                Map<String, Object> item = new HashMap<>();
                item.put("tarefa", t.getTaskName());
                item.put("concluida", t.isCompleted());
                item.put("atribuida_a", t.getAssignedCrewId() != null ? t.getAssignedCrewId() : "Ninguém");
                checklistList.add(item);
            }
            context.put("checklist_hoje", checklistList);

            String systemPrompt = "Você é o Consultor Técnico Sênior do JPL da NASA.\n"
                    + "Analisa o estado da missão Mars Ares I e orienta o Diretor de Missão.\n"
                    + "Tom: especialista real da NASA — técnico, preciso, calmo sob pressão.\n"
                    + "\n"
                    + "Responda APENAS em JSON válido:\n"
                    + "{\n"
                    + "  \"situacao_geral\": \"NOMINAL | ATENÇÃO | CRÍTICO | EMERGÊNCIA | BLACKOUT\",\n"
                    + "  \"avaliacao\": \"2-3 frases sobre o estado atual\",\n"
                    + "  \"prioridades\": [\n"
                    + "    {\"urgencia\": \"imediata/próximos sols/monitorar\", \"acao\": \"o que fazer\", \"motivo\": \"por que\"}\n"
                    + "  ],\n"
                    + "  \"risco_missao\": 0-100,\n"
                    + "  \"distancia_terra\": \"X milhões km\",\n"
                    + "  \"tempo_sinal\": \"X minutos X segundos\",\n"
                    + "  \"nota_cientifica\": \"fato real da NASA sobre a situação atual\"\n"
                    + "}\n"
                    + "\n"
                    + "Responda em português brasileiro. Máximo 200 palavras.";

            String userContent = "Estado atual da missão:\n"
                    + objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(context);

            String text = callOpenAi(systemPrompt, userContent, 800, true);

            AdvisorAnalysis parsed = objectMapper.readValue(text, AdvisorAnalysis.class);

            AdvisorAnalysis result = new AdvisorAnalysis();
            result.setSituacaoGeral(parsed.getSituacaoGeral() != null ? parsed.getSituacaoGeral() : "ATENÇÃO");
            result.setAvaliacao(parsed.getAvaliacao() != null ? parsed.getAvaliacao() : "Análise indisponível.");
            result.setPrioridades(parsed.getPrioridades() != null ? parsed.getPrioridades() : new ArrayList<>());
            result.setRiscoMissao(parsed.getRiscoMissao());
            result.setDistanciaTerra(parsed.getDistanciaTerra() != null ? parsed.getDistanciaTerra()
                    : Math.round(mission.getDistanceKm() / 1_000_000.0) + " milhões km");
            result.setTempoSinal(parsed.getTempoSinal() != null ? parsed.getTempoSinal()
                    : Math.round(signalMinutes) + " minutos");
            result.setNotaCientifica(parsed.getNotaCientifica() != null ? parsed.getNotaCientifica()
                    : "Análise científica indisponível.");
            return result;

        } catch (Exception e) {
            log.warn("[OpenAI] Falha ao gerar análise do Advisor", e);
            return buildAdvisorFallback(mission);
        }
    }

    private AdvisorAnalysis buildAdvisorFallback(Mission mission) {
        AdvisorAnalysis fallback = new AdvisorAnalysis();
        fallback.setSituacaoGeral("ATENÇÃO");
        fallback.setAvaliacao("Sistema de análise temporariamente indisponível. Monitore recursos críticos.");

        AdvisorAnalysis.Priority p = new AdvisorAnalysis.Priority();
        p.setUrgencia("monitorar");
        p.setAcao("Verificar todos os sistemas manualmente");
        p.setMotivo("Falha no sistema de análise automatizada");
        List<AdvisorAnalysis.Priority> prios = new ArrayList<>();
        prios.add(p);
        fallback.setPrioridades(prios);

        fallback.setRiscoMissao(50.0);
        fallback.setDistanciaTerra(Math.round(mission.getDistanceKm() / 1_000_000.0) + " milhões km");
        fallback.setTempoSinal(String.format("%.0f minutos", GameConstants.getSignalMinutes(mission.getDistanceKm())));
        fallback.setNotaCientifica("A missão Mars Ares I segue trajetória de transferência de Hohmann.");
        return fallback;
    }

    // -------------------------------------------------------------------------
    // Method 2: generateProactiveAdvisorMessage
    // -------------------------------------------------------------------------

    public String generateProactiveAdvisorMessage(MissionEvent event, Mission mission, double signalMinutes) {
        try {
            String systemPrompt = "Você é o Consultor Técnico Sênior do JPL da NASA.\n"
                    + "Uma nova crise foi detectada na missão Mars Ares I: " + event.getEventName() + ".\n"
                    + "Descrição: " + event.getDescription() + "\n"
                    + "Severidade: " + event.getSeverity() + "\n"
                    + "Atraso de sinal atual: " + Math.round(signalMinutes) + " minutos.\n"
                    + "\n"
                    + "Escreva um breve alerta (1-2 frases) para o Diretor de Missão.\n"
                    + "Seja direto, técnico e recomende a ação imediata.\n"
                    + "Responda APENAS com o texto do alerta, em português brasileiro.\n"
                    + "Tom: especialista da NASA - calmo, mas urgente se severidade for alta.";

            String result = callOpenAi(systemPrompt, systemPrompt, 150, false);
            return result != null ? result.trim()
                    : "Alerta JPL: Crise de " + event.getEventName() + " detectada. Recomenda-se resposta imediata.";
        } catch (Exception e) {
            return "Alerta JPL: Crise de " + event.getEventName() + " detectada. Avalie o impacto nos recursos.";
        }
    }

    // -------------------------------------------------------------------------
    // Method 3: generateCrewMessage
    // -------------------------------------------------------------------------

    public String generateCrewMessage(
            CrewMember crewMember,
            String emoji,
            String personality,
            Mission mission,
            double signalMinutes,
            List<MissionEvent> activeEvents) {

        try {
            String activeEventDesc = (activeEvents != null && !activeEvents.isEmpty())
                    ? activeEvents.stream()
                            .map(MissionEvent::getEventName)
                            .collect(Collectors.joining(", "))
                    : "Nenhum";

            String systemPrompt = "Você é " + crewMember.getCrewName() + ", " + crewMember.getRole()
                    + " da missão Mars Ares I. Dia " + mission.getMissionDay() + " de missão.\n"
                    + "Distância da Terra: " + Math.round(mission.getDistanceKm() / 1_000_000.0)
                    + " milhões km. Atraso de sinal: " + Math.round(signalMinutes) + " minutos.\n"
                    + "Sua personality: " + personality + "\n"
                    + "Estado atual: saúde " + Math.round(crewMember.getHealth())
                    + "%, moral " + Math.round(crewMember.getMorale())
                    + "%, fadiga " + Math.round(crewMember.getFatigue()) + "%\n"
                    + "Evento ativo: " + activeEventDesc + "\n"
                    + "\n"
                    + "Escreva uma mensagem curta (2-4 frases) para o Diretor de Missão.\n"
                    + "Reflita seu estado psicológico real. Inclua detalhe técnico do seu papel.\n"
                    + "Deixe transparecer o peso do isolamento se missão > dia 60.\n"
                    + "IMPORTANTE: Se não houver eventos ativos e o estado for nominal, evite mensagens genéricas como \"sistemas normais\". "
                    + "Em vez disso, fale sobre a rotina, pensamentos sobre Marte ou sentimentos pessoais.\n"
                    + "OBRIGATORIAMENTE em português brasileiro.\n"
                    + "Use sempre 'dias' para unidade de tempo de missão. Nunca use 'turnos'.\n"
                    + "Responda apenas com o texto da mensagem, sem formatação.";

            String result = callOpenAi(systemPrompt, systemPrompt, 200, false);
            return result != null ? result.trim()
                    : crewMember.getCrewName() + " reportando. Rotina de manutenção em andamento.";
        } catch (Exception e) {
            return crewMember.getCrewName() + " reportando. Seguindo protocolos de missão no dia "
                    + mission.getMissionDay() + ".";
        }
    }

    // -------------------------------------------------------------------------
    // Method 4: generateBlackoutBurstMessage
    // -------------------------------------------------------------------------

    public String generateBlackoutBurstMessage(
            CrewMember crewMember,
            String personality,
            Mission mission,
            int blackoutDuration) {

        try {
            String systemPrompt = "Você é " + crewMember.getCrewName() + ", " + crewMember.getRole()
                    + " da missão Mars Ares I.\n"
                    + "Acabou de terminar um blackout de comunicação de " + blackoutDuration
                    + " dias causado por uma tempestade solar.\n"
                    + "Durante o blackout não havia contato com a Terra.\n"
                    + "Sua personality: " + personality + "\n"
                    + "Estado da missão: dia " + mission.getMissionDay() + ", distância "
                    + Math.round(mission.getDistanceKm() / 1_000_000.0) + " milhões km.\n"
                    + "\n"
                    + "Escreva uma mensagem curta (2-3 frases) descrevendo o que aconteceu durante o silêncio e como você está.\n"
                    + "IMPORTANTE: responda OBRIGATORIAMENTE em português brasileiro.\n"
                    + "Responda apenas com o texto da mensagem, sem formatação.";

            String result = callOpenAi(systemPrompt, systemPrompt, 150, false);
            return result != null ? result.trim()
                    : "Sinal restaurado após " + blackoutDuration + " dias de blackout. "
                            + crewMember.getCrewName() + " reportando.";
        } catch (Exception e) {
            return "Sinal restaurado. " + crewMember.getCrewName() + " reportando após "
                    + blackoutDuration + " dias de silêncio.";
        }
    }

    // -------------------------------------------------------------------------
    // Method 5: generateAutonomyMessage
    // Called by AutonomyEngineService with (crewMember, event, turnsActive, signalMinutes)
    // Personality is resolved from GameConstants if not provided explicitly.
    // -------------------------------------------------------------------------

    /**
     * Overload matching the existing AutonomyEngineService call site.
     * Looks up crew personality from GameConstants.
     */
    public String generateAutonomyMessage(
            CrewMember crewMember,
            MissionEvent event,
            int turnsWithoutOrder,
            double signalMinutes) {

        String personality = resolvePersonality(crewMember.getCrewId());
        return generateAutonomyMessage(crewMember, personality, event, turnsWithoutOrder, signalMinutes);
    }

    /**
     * Full version accepting explicit personality string.
     */
    public String generateAutonomyMessage(
            CrewMember crewMember,
            String personality,
            MissionEvent event,
            int turnsWithoutOrder,
            double signalMinutes) {

        try {
            String systemPrompt = "Você é " + crewMember.getCrewName() + ", " + crewMember.getRole()
                    + " da missão Mars Ares I.\n"
                    + "A Terra não respondeu há " + turnsWithoutOrder
                    + " dias. Há uma crise ativa: " + event.getDescription() + ".\n"
                    + "Você precisa agir autonomamente para proteger a tripulação.\n"
                    + "Sua personality: " + personality + "\n"
                    + "\n"
                    + "Escreva em 1-2 frases a ação autônoma que você tomou e por que,\n"
                    + "no formato de log de missão. Ex: \"Iniciei protocolo de racionamento de emergência\n"
                    + "sem autorização da Terra. A situação não permitia esperar mais "
                    + Math.round(signalMinutes) + " minutos de atraso de sinal.\"\n"
                    + "IMPORTANTE: responda OBRIGATORIAMENTE em português brasileiro.\n"
                    + "Use sempre 'dias' para unidade de tempo de missão. Nunca use 'turnos'.\n"
                    + "Responda apenas com o texto do log, sem formatação.";

            String result = callOpenAi(systemPrompt, systemPrompt, 150, false);
            return result != null ? result.trim()
                    : crewMember.getCrewName() + " tomou ação autônoma diante da crise. Terra não respondeu a tempo.";
        } catch (Exception e) {
            return crewMember.getCrewName() + " iniciou protocolo de emergência sem autorização da Terra após "
                    + turnsWithoutOrder + " dias sem resposta.";
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private String resolvePersonality(String crewId) {
        CrewDefinition def = GameConstants.getCrewDef(crewId);
        return def != null ? def.personality() : "profissional, dedicado à missão";
    }
}

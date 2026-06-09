package com.groundcontrol.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaInitializer.class);

    private final JdbcTemplate jdbcTemplate;

    public SchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final List<String> CREATE_STATEMENTS = List.of(
            "CREATE TABLE missions (\n" +
            "  id                    VARCHAR2(36)   PRIMARY KEY,\n" +
            "  player_name           VARCHAR2(255)  NOT NULL,\n" +
            "  mission_name          VARCHAR2(255)  DEFAULT 'Ares I' NOT NULL,\n" +
            "  current_turn          NUMBER(10,0)   DEFAULT 0 NOT NULL,\n" +
            "  current_sol           NUMBER(10,0)   DEFAULT 0 NOT NULL,\n" +
            "  mission_day           NUMBER(10,0)   DEFAULT 0 NOT NULL,\n" +
            "  phase                 NUMBER(10,0)   DEFAULT 1 NOT NULL,\n" +
            "  distance_km           FLOAT          DEFAULT 0 NOT NULL,\n" +
            "  score                 NUMBER(10,0)   DEFAULT 0 NOT NULL,\n" +
            "  in_blackout           NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  blackout_ends_at_turn NUMBER(10,0),\n" +
            "  status                VARCHAR2(50)   DEFAULT 'active' NOT NULL,\n" +
            "  started_at            TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL,\n" +
            "  updated_at            TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")",

            "CREATE TABLE crew_status (\n" +
            "  id               VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id       VARCHAR2(36)   NOT NULL,\n" +
            "  crew_id          VARCHAR2(50)   NOT NULL,\n" +
            "  crew_name        VARCHAR2(255)  NOT NULL,\n" +
            "  role             VARCHAR2(100)  NOT NULL,\n" +
            "  health           FLOAT          DEFAULT 100 NOT NULL,\n" +
            "  morale           FLOAT          DEFAULT 85  NOT NULL,\n" +
            "  fatigue          FLOAT          DEFAULT 20  NOT NULL,\n" +
            "  status           VARCHAR2(50)   DEFAULT 'nominal' NOT NULL,\n" +
            "  current_task_id  VARCHAR2(100),\n" +
            "  current_order_id VARCHAR2(36),\n" +
            "  task_ends_at_turn NUMBER(10,0),\n" +
            "  updated_at       TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")",

            "CREATE TABLE ship_resources (\n" +
            "  id            VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id    VARCHAR2(36)   NOT NULL,\n" +
            "  resource_key  VARCHAR2(100)  NOT NULL,\n" +
            "  current_value FLOAT          NOT NULL,\n" +
            "  max_value     FLOAT          NOT NULL,\n" +
            "  updated_at    TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")",

            "CREATE TABLE orders_queue (\n" +
            "  id                  VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id          VARCHAR2(36)   NOT NULL,\n" +
            "  order_type          VARCHAR2(100)  NOT NULL,\n" +
            "  order_name          VARCHAR2(255)  NOT NULL,\n" +
            "  target_crew_id      VARCHAR2(50),\n" +
            "  target_checklist_id VARCHAR2(36),\n" +
            "  target_event_id     VARCHAR2(36),\n" +
            "  executes_at_turn    NUMBER(10,0)   NOT NULL,\n" +
            "  sent_turn           NUMBER(10,0)   DEFAULT 0 NOT NULL,\n" +
            "  status              VARCHAR2(50)   DEFAULT 'pending' NOT NULL,\n" +
            "  result_text         CLOB,\n" +
            "  sent_at             TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL,\n" +
            "  executed_at         TIMESTAMP,\n" +
            "  duration_turns      NUMBER(10,0)   DEFAULT 1\n" +
            ")",

            "CREATE TABLE mission_events (\n" +
            "  id               VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id       VARCHAR2(36)   NOT NULL,\n" +
            "  turn_number      NUMBER(10,0)   NOT NULL,\n" +
            "  event_id         VARCHAR2(100)  NOT NULL,\n" +
            "  event_name       VARCHAR2(255)  NOT NULL,\n" +
            "  severity         VARCHAR2(50)   NOT NULL,\n" +
            "  description      CLOB           NOT NULL,\n" +
            "  is_resolved      NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  is_blackout      NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  resolved_by      VARCHAR2(100),\n" +
            "  affected_crew_id VARCHAR2(50),\n" +
            "  occurred_at      TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL,\n" +
            "  deadline_at      TIMESTAMP\n" +
            ")",

            "CREATE TABLE comms_log (\n" +
            "  id              VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id      VARCHAR2(36)   NOT NULL,\n" +
            "  turn_number     NUMBER(10,0)   NOT NULL,\n" +
            "  sender          VARCHAR2(255)  NOT NULL,\n" +
            "  sender_role     VARCHAR2(100)  NOT NULL,\n" +
            "  message         CLOB           NOT NULL,\n" +
            "  is_from_crew    NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  is_autonomous   NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  arrives_at_turn NUMBER(10,0)   NOT NULL,\n" +
            "  is_read         NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  sent_at         TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")",

            "CREATE TABLE advisor_logs (\n" +
            "  id           VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id   VARCHAR2(36)   NOT NULL,\n" +
            "  turn_number  NUMBER(10,0)   NOT NULL,\n" +
            "  context_data CLOB           NOT NULL,\n" +
            "  advice_text  CLOB           NOT NULL,\n" +
            "  risk_score   FLOAT          DEFAULT 0 NOT NULL,\n" +
            "  generated_at TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")",

            "CREATE TABLE checklists (\n" +
            "  id               VARCHAR2(36)   PRIMARY KEY,\n" +
            "  mission_id       VARCHAR2(36)   NOT NULL,\n" +
            "  sol              NUMBER(10,0)   NOT NULL,\n" +
            "  task_id          VARCHAR2(100)  NOT NULL,\n" +
            "  task_name        VARCHAR2(255)  NOT NULL,\n" +
            "  is_completed     NUMBER(1,0)    DEFAULT 0 NOT NULL,\n" +
            "  assigned_crew_id VARCHAR2(50)\n" +
            ")",

            // Trilha de auditoria de ações críticas (slide 26)
            "CREATE TABLE audit_log (\n" +
            "  id          VARCHAR2(36)   PRIMARY KEY,\n" +
            "  actor       VARCHAR2(255),\n" +
            "  action      VARCHAR2(100)  NOT NULL,\n" +
            "  target      VARCHAR2(255),\n" +
            "  ip          VARCHAR2(64),\n" +
            "  outcome     VARCHAR2(50)   NOT NULL,\n" +
            "  created_at  TIMESTAMP      DEFAULT SYSTIMESTAMP NOT NULL\n" +
            ")"
    );

    private static final List<String> ALTER_STATEMENTS = List.of(
            "ALTER TABLE crew_status ADD (current_task_id VARCHAR2(100), task_ends_at_turn NUMBER(10,0))",
            "ALTER TABLE crew_status ADD (current_order_id VARCHAR2(36))",
            "ALTER TABLE orders_queue ADD (duration_turns NUMBER(10,0) DEFAULT 1)",
            "ALTER TABLE orders_queue ADD (target_checklist_id VARCHAR2(36))",
            "ALTER TABLE orders_queue ADD (target_event_id VARCHAR2(36))"
    );

    @Override
    public void run(ApplicationArguments args) {
        log.info("[SchemaInitializer] Initializing database schema...");

        for (String sql : CREATE_STATEMENTS) {
            executeIgnoringExists(sql);
        }

        for (String sql : ALTER_STATEMENTS) {
            executeIgnoringExists(sql);
        }

        log.info("[SchemaInitializer] Schema initialization complete.");
    }

    private void executeIgnoringExists(String sql) {
        try {
            jdbcTemplate.execute(sql);
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg != null && (msg.contains("ORA-00955") || msg.contains("ORA-01430"))) {
                // table/column already exists — ignore silently
            } else {
                log.warn("Schema init warning: {}", msg);
            }
        }
    }
}

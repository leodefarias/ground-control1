package com.groundcontrol.web;

import org.springframework.web.util.HtmlUtils;

/**
 * Sanitização de texto livre que volta ao cliente (slide 7). Escapa caracteres
 * de marcação para neutralizar XSS (ex.: {@code <script>}). A defesa contra SQLi
 * já é dada pelos PreparedStatements do JdbcTemplate (parâmetros "?").
 */
public final class Sanitizer {

    private Sanitizer() {}

    public static String clean(String input) {
        if (input == null) return null;
        return HtmlUtils.htmlEscape(input.trim());
    }
}

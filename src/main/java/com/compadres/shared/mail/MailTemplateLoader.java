package com.compadres.shared.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Componente utilitario encargado de cargar plantillas HTML de correo desde
 * {@code classpath:templates/mail/} y realizar el reemplazo dinámico de variables.
 */
@Slf4j
@Component
public class MailTemplateLoader {

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    /**
     * Carga y procesa una plantilla HTML reemplazando los marcadores {@code {{key}}}.
     *
     * @param templateName Nombre del archivo en {@code templates/mail/} (ej. "password-reset.html").
     * @param variables    Mapa de pares clave-valor para sustitución.
     * @return Contenido HTML final procesado.
     */
    public String loadTemplate(String templateName, Map<String, String> variables) {
        String rawTemplate = templateCache.computeIfAbsent(templateName, this::readClasspathTemplate);
        String processed = rawTemplate;
        if (variables != null) {
            for (Map.Entry<String, String> entry : variables.entrySet()) {
                String placeholder = "{{" + entry.getKey() + "}}";
                String replacement = entry.getValue() != null
                        ? HtmlUtils.htmlEscape(entry.getValue(), StandardCharsets.UTF_8.name())
                        : "";
                processed = processed.replace(placeholder, replacement);
            }
        }
        return processed;
    }

    private String readClasspathTemplate(String templateName) {
        String path = "templates/mail/" + templateName;
        ClassPathResource resource = new ClassPathResource(path);
        try (InputStream inputStream = resource.getInputStream()) {
            return StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            log.error("No se pudo cargar la plantilla de correo en {}: {}", path, ex.getMessage(), ex);
            throw new IllegalStateException("Error al leer la plantilla de correo: " + templateName, ex);
        }
    }
}

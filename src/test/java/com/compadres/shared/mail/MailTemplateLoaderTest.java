package com.compadres.shared.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MailTemplateLoaderTest {

    private final MailTemplateLoader loader = new MailTemplateLoader();

    @Test
    @DisplayName("Debe cargar y sustituir variables en password-reset.html")
    void loadPasswordResetTemplate() {
        Map<String, String> vars = Map.of(
                "recipient", "Carlos Santana",
                "otpCode", "123456",
                "expirationMinutes", "15"
        );

        String html = loader.loadTemplate("password-reset.html", vars);

        assertThat(html).contains("Carlos Santana");
        assertThat(html).contains("123456");
        assertThat(html).contains("15 minutos");
        assertThat(html).contains("cid:logoImage");
    }

    @Test
    @DisplayName("Debe cargar y sustituir variables en account-activation.html")
    void loadAccountActivationTemplate() {
        Map<String, String> vars = Map.of(
                "recipient", "María Gómez",
                "otpCode", "654321",
                "expirationMinutes", "15"
        );

        String html = loader.loadTemplate("account-activation.html", vars);

        assertThat(html).contains("María Gómez");
        assertThat(html).contains("654321");
        assertThat(html).contains("15 minutos");
        assertThat(html).contains("Activación de Cuenta");
    }

    @Test
    @DisplayName("Debe cargar y sustituir variables en project-status-update.html")
    void loadProjectStatusUpdateTemplate() {
        Map<String, String> vars = Map.of(
                "recipient", "Juan Pérez",
                "projectTitle", "Comedor Imperial",
                "statusName", "Listo para entrega",
                "statusMessage", "El mueble está listo para ser entregado / instalado"
        );

        String html = loader.loadTemplate("project-status-update.html", vars);

        assertThat(html).contains("Juan Pérez");
        assertThat(html).contains("Comedor Imperial");
        assertThat(html).contains("Listo para entrega");
        assertThat(html).contains("El mueble está listo para ser entregado / instalado");
    }

    @Test
    @DisplayName("Debe escapar etiquetas HTML en variables para prevenir inyección HTML en correos")
    void escapesHtmlInVariables() {
        Map<String, String> vars = Map.of(
                "recipient", "<script>alert(1)</script><a href=\"https://evil.test\">Haz clic</a>",
                "otpCode", "123456",
                "expirationMinutes", "15"
        );

        String html = loader.loadTemplate("password-reset.html", vars);

        assertThat(html).doesNotContain("<script>");
        assertThat(html).doesNotContain("href=\"https://evil.test\"");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
    }

    @Test
    @DisplayName("Debe lanzar excepción si el archivo de plantilla no existe")
    void throwsWhenTemplateNotFound() {
        assertThatThrownBy(() -> loader.loadTemplate("non-existent.html", Map.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Error al leer la plantilla de correo");
    }
}

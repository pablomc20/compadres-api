package com.compadres.shared.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmtpMailService implements MailService {

    private final JavaMailSender mailSender;
    private final MailTemplateLoader mailTemplateLoader;

    @Value("${spring.mail.username:soporte@compadres.com}")
    private String fromEmail;

    @Value("${app.mail.from-name:Carpintería Los Compadres}")
    private String fromName;

    @Async
    @Override
    public void sendPasswordResetOtp(String toEmail, String recipient, String otpCode, int expirationMinutes) {
        String greetingName = sanitizeRecipient(recipient);
        String subject = otpCode + " es tu código de recuperación de contraseña";

        System.out.println(subject);

        Map<String, String> variables = Map.of(
                "recipient", greetingName,
                "otpCode", otpCode,
                "expirationMinutes", String.valueOf(expirationMinutes)
        );

        String htmlBody = mailTemplateLoader.loadTemplate("password-reset.html", variables);
        String textBody = """
                Hola, %s:

                Tu código de verificación para restablecer tu contraseña es: %s

                Este código es válido durante los próximos %d minutos.

                Si no solicitaste este cambio, puedes ignorar este mensaje.

                Atentamente,
                Carpintería Los Compadres
                """.formatted(greetingName, otpCode, expirationMinutes);

        sendMimeEmail(toEmail, subject, textBody, htmlBody, "OTP de recuperación");
    }

    @Async
    @Override
    public void sendAccountActivationOtp(String toEmail, String recipient, String otpCode, int expirationMinutes) {
        String greetingName = sanitizeRecipient(recipient);
        String subject = otpCode + " es tu código para activar tu cuenta";

        Map<String, String> variables = Map.of(
                "recipient", greetingName,
                "otpCode", otpCode,
                "expirationMinutes", String.valueOf(expirationMinutes)
        );

        String htmlBody = mailTemplateLoader.loadTemplate("account-activation.html", variables);
        String textBody = """
                ¡Hola, %s!

                Gracias por unirte a Carpintería Los Compadres. Tu código para activar tu cuenta y verificar tu correo es: %s

                Este código es válido durante los próximos %d minutos.

                Al verificar tu correo podrás recibir notificaciones automáticas y fotos del avance de tu mueble.

                Atentamente,
                Carpintería Los Compadres
                """.formatted(greetingName, otpCode, expirationMinutes);

        sendMimeEmail(toEmail, subject, textBody, htmlBody, "OTP de activación de cuenta");
    }

    @Async
    @Override
    public void sendProjectStatusNotification(String toEmail, String recipient, String projectTitle, String statusName, String statusMessage) {
        String greetingName = sanitizeRecipient(recipient);
        String title = (projectTitle != null && !projectTitle.isBlank()) ? projectTitle.trim() : "Proyecto";
        String subject = "Actualización de tu proyecto: " + title + " (" + statusName + ")";

        Map<String, String> variables = Map.of(
                "recipient", greetingName,
                "projectTitle", title,
                "statusName", statusName != null ? statusName : "",
                "statusMessage", statusMessage != null ? statusMessage : ""
        );

        String htmlBody = mailTemplateLoader.loadTemplate("project-status-update.html", variables);
        String textBody = """
                ¡Hola, %s!

                Te notificamos que tu proyecto "%s" se encuentra en un nuevo estado: %s.

                %s

                Hemos adjuntado nuevas fotografías a tu expediente. Puedes consultarlas ingresando a tu portal de cliente en /mi-proyecto.

                Atentamente,
                Carpintería Los Compadres
                """.formatted(greetingName, title, statusName, statusMessage);

        sendMimeEmail(toEmail, subject, textBody, htmlBody, "notificación de estatus de proyecto");
    }

    private void sendMimeEmail(String toEmail, String subject, String textBody, String htmlBody, String emailTypeDescription) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name());

            helper.setFrom(new InternetAddress(fromEmail, fromName, StandardCharsets.UTF_8.name()));
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(textBody, htmlBody);

            // Adjuntamos el logo como recurso inline usando Content-ID (cid:logoImage)
            ClassPathResource logoResource = new ClassPathResource("static/icon-los-compadres.png");
            if (logoResource.exists()) {
                helper.addInline("logoImage", logoResource, "image/png");
            } else {
                log.warn("No se encontró el recurso del logo en static/icon-los-compadres.png");
            }

            mailSender.send(message);
            log.info("Correo de {} enviado exitosamente a {}", emailTypeDescription, toEmail);

        } catch (MessagingException ex) {
            log.error("Error al construir o enviar el correo de {} a {}: {}", emailTypeDescription, toEmail, ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("Excepción inesperada al enviar el correo de {} a {}: {}", emailTypeDescription, toEmail, ex.getMessage(), ex);
        }
    }

    private String sanitizeRecipient(String recipient) {
        return (recipient != null && !recipient.isBlank()) ? recipient.trim() : "Estimado(a) cliente";
    }
}

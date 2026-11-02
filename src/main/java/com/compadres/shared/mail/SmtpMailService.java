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

@Slf4j
@Service
@RequiredArgsConstructor
public class SmtpMailService implements MailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:soporte@compadres.com}")
    private String fromEmail;

    @Value("${app.mail.from-name:Carpintería Los Compadres}")
    private String fromName;

    @Async
    @Override
    public void sendPasswordResetOtp(String toEmail, String recipient, String otpCode, int expirationMinutes) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name());

            helper.setFrom(new InternetAddress(fromEmail, fromName, StandardCharsets.UTF_8.name()));
            helper.setTo(toEmail);
            helper.setSubject(otpCode + " es tu código de recuperación de contraseña");

            String htmlBody = buildPasswordResetHtml(recipient, otpCode, expirationMinutes);
            String textBody = buildPasswordResetPlainText(recipient, otpCode, expirationMinutes);
            helper.setText(textBody, htmlBody);

            // Adjuntamos el logo como recurso inline usando Content-ID (cid:logoImage)
            ClassPathResource logoResource = new ClassPathResource("static/icon-los-compadres.png");
            if (logoResource.exists()) {
                helper.addInline("logoImage", logoResource, "image/png");
            } else {
                log.warn("No se encontró el recurso del logo en static/icon-los-compadres.png");
            }

            mailSender.send(message);
            log.info("Correo OTP de recuperación enviado exitosamente a {}", toEmail);

        } catch (MessagingException ex) {
            log.error("Error al construir o enviar el correo OTP a {}: {}", toEmail, ex.getMessage(), ex);
        } catch (Exception ex) {
            log.error("Excepción inesperada al enviar el correo a {}: {}", toEmail, ex.getMessage(), ex);
        }
    }

    private String buildPasswordResetHtml(String recipient, String otpCode, int expirationMinutes) {
        String greetingName = (recipient != null && !recipient.isBlank()) ? recipient.trim() : "Estimado(a) cliente";

        return """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Recuperación de Contraseña</title>
                </head>
                <body style="margin: 0; padding: 0; background-color: #EAE0D5; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; color: #191614;">
                    <table role="presentation" border="0" cellpadding="0" cellspacing="0" width="100%%" style="background-color: #EAE0D5; padding: 30px 15px;">
                        <tr>
                            <td align="center">
                                <table role="presentation" border="0" cellpadding="0" cellspacing="0" width="100%%" style="max-width: 560px; background-color: #F6F1EB; border-radius: 12px; border: 1px solid #C6AC8F; overflow: hidden; box-shadow: 0 4px 15px rgba(25, 22, 20, 0.08);">
                                    <!-- Header con Logo -->
                                    <tr>
                                        <td align="center" style="background-color: #22333B; padding: 25px 20px;">
                                            <img src="cid:logoImage" alt="Carpintería Los Compadres" width="110" style="display: block; max-height: 110px; width: auto; border: 0;" />
                                            <h1 style="color: #EAE0D5; font-size: 20px; margin: 12px 0 0 0; font-weight: 600; letter-spacing: 0.5px;">Carpintería Los Compadres</h1>
                                            <p style="color: #C6AC8F; font-size: 13px; margin: 4px 0 0 0;">Los Compadres</p>
                                        </td>
                                    </tr>
                                    <!-- Contenido Principal -->
                                    <tr>
                                        <td style="padding: 35px 30px;">
                                            <h2 style="font-size: 18px; color: #191614; margin-top: 0; font-weight: 600;">Hola, %s</h2>
                                            <p style="font-size: 14px; line-height: 1.6; color: #5E503F; margin: 12px 0 20px 0;">
                                                Recibimos una solicitud para restablecer la contraseña de tu cuenta. Utiliza el siguiente código de verificación temporal para continuar con el proceso:
                                            </p>
                                            <!-- Bloque del Código OTP -->
                                            <div align="center" style="margin: 28px 0;">
                                                <div style="display: inline-block; background-color: #22333B; border: 2px solid #B86C45; border-radius: 8px; padding: 14px 32px; letter-spacing: 8px; font-size: 28px; font-weight: bold; color: #EAE0D5; text-align: center; font-family: Consolas, 'Courier New', monospace; user-select: all; -webkit-user-select: all;">
                                                    %s
                                                </div>
                                            </div>
                                            <p style="font-size: 13px; line-height: 1.5; color: #5E503F; text-align: center; margin: 0 0 20px 0;">
                                                ⏱️ Tu código de verificación es <strong>%s</strong> y es válido durante los próximos <strong>%d minutos</strong>.
                                            </p>
                                            <hr style="border: none; border-top: 1px solid #C6AC8F; margin: 25px 0;" />
                                            <p style="font-size: 12px; line-height: 1.5; color: #5E503F; margin: 0;">
                                                <strong>¿No solicitaste este cambio?</strong> Si no realizaste esta solicitud, puedes ignorar este mensaje de forma segura; tu contraseña seguirá siendo la misma.
                                            </p>
                                        </td>
                                    </tr>
                                    <!-- Footer -->
                                    <tr>
                                        <td align="center" style="background-color: #EAE0D5; padding: 18px 20px; border-top: 1px solid #C6AC8F;">
                                            <p style="font-size: 12px; color: #5E503F; margin: 0;">
                                                © Carpintería Los Compadres • Diseño y fabricación a medida
                                            </p>
                                        </td>
                                    </tr>
                                </table>
                            </td>
                        </tr>
                    </table>
                </body>
                </html>
                """
                .formatted(greetingName, otpCode, otpCode, expirationMinutes);
    }

    private String buildPasswordResetPlainText(String recipient, String otpCode, int expirationMinutes) {
        String greetingName = (recipient != null && !recipient.isBlank()) ? recipient.trim() : "Estimado(a) cliente";
        return """
                Hola, %s:

                Tu código de verificación para restablecer tu contraseña es: %s

                Este código es válido durante los próximos %d minutos.

                Si no solicitaste este cambio, puedes ignorar este mensaje.

                Atentamente,
                Carpintería Los Compadres
                """.formatted(greetingName, otpCode, expirationMinutes);
    }
}

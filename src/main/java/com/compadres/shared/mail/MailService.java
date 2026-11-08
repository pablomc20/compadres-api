package com.compadres.shared.mail;

public interface MailService {

    /**
     * Envía el correo con el código OTP para restablecimiento de contraseña.
     *
     * @param toEmail           Dirección de correo destino.
     * @param recipient         Nombre del destinatario.
     * @param otpCode           Código de 6 dígitos.
     * @param expirationMinutes Minutos de vigencia del código.
     */
    void sendPasswordResetOtp(String toEmail, String recipient, String otpCode, int expirationMinutes);

    /**
     * Envía el correo con el código OTP para activación de cuenta y verificación de correo.
     *
     * @param toEmail           Dirección de correo destino.
     * @param recipient         Nombre del destinatario.
     * @param otpCode           Código de 6 dígitos.
     * @param expirationMinutes Minutos de vigencia del código.
     */
    void sendAccountActivationOtp(String toEmail, String recipient, String otpCode, int expirationMinutes);

    /**
     * Envía notificación de actualización de estado de proyecto cuando está terminado o entregado con fotos.
     *
     * @param toEmail       Dirección de correo destino.
     * @param recipient     Nombre del destinatario.
     * @param projectTitle  Título del proyecto.
     * @param statusName    Nombre del nuevo estado (ej. "Listo para entrega", "Entregado").
     * @param statusMessage Mensaje descriptivo del avance.
     */
    void sendProjectStatusNotification(String toEmail, String recipient, String projectTitle, String statusName, String statusMessage);
}

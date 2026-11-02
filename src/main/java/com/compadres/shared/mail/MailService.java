package com.compadres.shared.mail;

public interface MailService {

    /**
     * Envía el correo con el código OTP para restablecimiento de contraseña.
     *
     * @param toEmail   Dirección de correo destino.
     * @param recipient Nombre del destinatario.
     * @param otpCode   Código de 6 dígitos.
     * @param expirationMinutes Minutos de vigencia del código.
     */
    void sendPasswordResetOtp(String toEmail, String recipient, String otpCode, int expirationMinutes);
}

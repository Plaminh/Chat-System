package com.chat.server.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Sends temporary passwords through SMTP. Spring Boot creates a {@link JavaMailSender} only when
 * {@code spring.mail.host} is configured, so the sender is resolved lazily: the server still starts
 * without SMTP settings and only password recovery fails (and rolls back) until they are provided.
 */
@Component
public class SmtpPasswordResetEmailSender implements PasswordResetEmailSender {
  private final ObjectProvider<JavaMailSender> mailSenderProvider;
  private final String senderAddress;

  public SmtpPasswordResetEmailSender(
      ObjectProvider<JavaMailSender> mailSenderProvider,
      @Value("${spring.mail.username:}") String senderAddress) {
    this.mailSenderProvider = mailSenderProvider;
    this.senderAddress = senderAddress;
  }

  @Override
  public void sendTemporaryPassword(String recipient, String temporaryPassword) {
    JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
    if (mailSender == null) {
      throw new IllegalStateException(
          "SMTP is not configured: set spring.mail.host in .env or server.properties");
    }
    if (senderAddress.isBlank()) {
      throw new IllegalStateException(
          "SMTP username must be configured: set spring.mail.username in .env or"
              + " server.properties");
    }

    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(senderAddress);
    message.setTo(recipient);
    message.setSubject("Your Chat System temporary password");
    message.setText(
        "Your Chat System password was reset. Your temporary password is:\n\n"
            + temporaryPassword
            + "\n\nUse it to sign in to your account.");
    mailSender.send(message);
  }
}

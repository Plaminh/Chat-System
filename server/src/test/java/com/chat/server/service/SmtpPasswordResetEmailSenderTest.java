package com.chat.server.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpPasswordResetEmailSenderTest {

  @Test
  void canBeCreatedWithoutSmtpConfigurationAndFailsOnlyWhenSending() {
    SmtpPasswordResetEmailSender sender = new SmtpPasswordResetEmailSender(provider(null), "");

    IllegalStateException error =
        assertThrows(
            IllegalStateException.class,
            () -> sender.sendTemporaryPassword("user@example.com", "Temp123"));
    assertTrue(error.getMessage().contains("spring.mail.host"));
  }

  @Test
  void rejectsMissingSenderAddressWithoutSending() {
    JavaMailSender mailSender = mock(JavaMailSender.class);
    SmtpPasswordResetEmailSender sender =
        new SmtpPasswordResetEmailSender(provider(mailSender), " ");

    assertThrows(
        IllegalStateException.class,
        () -> sender.sendTemporaryPassword("user@example.com", "Temp123"));
    verify(mailSender, never()).send(any(SimpleMailMessage.class));
  }

  @Test
  void sendsTheTemporaryPasswordWhenSmtpIsConfigured() {
    JavaMailSender mailSender = mock(JavaMailSender.class);
    SmtpPasswordResetEmailSender sender =
        new SmtpPasswordResetEmailSender(provider(mailSender), "noreply@example.com");

    sender.sendTemporaryPassword("user@example.com", "Temp123");

    ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mailSender).send(message.capture());
    assertEquals("noreply@example.com", message.getValue().getFrom());
    assertEquals("user@example.com", message.getValue().getTo()[0]);
    assertTrue(message.getValue().getText().contains("Temp123"));
  }

  private static ObjectProvider<JavaMailSender> provider(JavaMailSender mailSender) {
    StaticListableBeanFactory beans = new StaticListableBeanFactory();
    if (mailSender != null) {
      beans.addBean("mailSender", mailSender);
    }
    return beans.getBeanProvider(JavaMailSender.class);
  }
}

package com.carlos.helpdesk.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class MailPasswordResetNotifierTest {

    @Test
    void deveEnviarParaOEmailDoUsuarioComONomeEOLink() {
        JavaMailSender sender = mock(JavaMailSender.class);
        PasswordResetProperties props = new PasswordResetProperties(
                "http://localhost:4200/redefinir-senha", Duration.ofMinutes(30), "HelpDesk <no-reply@helpdesk.local>");
        MailPasswordResetNotifier notifier = new MailPasswordResetNotifier(sender, props);

        notifier.sendResetLink("ana@empresa.com", "Ana", "http://localhost:4200/redefinir-senha?token=abc");

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(sent.capture());
        assertThat(sent.getValue().getTo()).containsExactly("ana@empresa.com");
        assertThat(sent.getValue().getText())
                .contains("Olá, Ana.")
                .contains("token=abc")
                .contains("30 minutos");
    }
}

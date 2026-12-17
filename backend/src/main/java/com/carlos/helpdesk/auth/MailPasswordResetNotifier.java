package com.carlos.helpdesk.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MailPasswordResetNotifier implements PasswordResetNotifier {

    private final JavaMailSender mailSender;
    private final PasswordResetProperties props;

    @Async
    @Override
    public void sendResetLink(String to, String name, String link) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.mailFrom());
        message.setTo(name);
        message.setSubject("HelpDesk: redefinição de senha");
        message.setText("""
                Olá, %s.

                Recebemos um pedido para redefinir a sua senha. Para criar uma nova, acesse:
                %s

                O link vale por %d minutos e só pode ser usado uma vez.
                Se você não pediu a redefinição, ignore este e-mail: sua senha continua a mesma.
                """.formatted(name, link, props.tokenTtl().toMinutes()));
        try {
            mailSender.send(message);
        } catch (MailException e) {
            // Nunca registre o link no log: ele contém o token
            log.error("Falha ao enviar o e-mail de redefinição de senha", e);
        }
    }
}

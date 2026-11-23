package com.familytree.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final String host;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${spring.mail.host:}") String host,
                       @Value("${app.mail.from}") String from) {
        this.sender = sender;
        this.host = host;
        this.from = from;
    }

    public boolean send(String to, String subject, String body) {
        JavaMailSender mailSender = sender.getIfAvailable();
        if (host == null || host.isBlank() || mailSender == null) {
            log.info("SMTP non configuré, e-mail non envoyé à {} : {}", to, body);
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            return true;
        } catch (RuntimeException e) {
            log.warn("Échec de l'envoi de l'e-mail à {} : {}", to, e.getMessage());
            return false;
        }
    }
}

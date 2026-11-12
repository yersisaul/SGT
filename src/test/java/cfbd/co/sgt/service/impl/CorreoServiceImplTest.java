package cfbd.co.sgt.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;

import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

/**
 * Un destinatario con correo inválido o rechazado por el SMTP no impide que
 * el correo les llegue a los demás (revisión 2026-11-12).
 */
class CorreoServiceImplTest {

    @Test
    void unDestinatarioQueFallaNoDetieneAlResto() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        TemplateEngine templateEngine = mock(TemplateEngine.class);
        when(templateEngine.process(anyString(), any(IContext.class))).thenReturn("<p>Hola</p>");
        when(mailSender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));

        List<String> entregados = new ArrayList<>();
        doAnswer(invocacion -> {
            MimeMessage mensaje = invocacion.getArgument(0);
            String para = mensaje.getRecipients(Message.RecipientType.TO)[0].toString();
            switch (para) {
                case "rechazado@cfbd.co" -> throw new MailSendException("550 Mailbox unavailable");
                case "inesperado@cfbd.co" -> throw new IllegalStateException("fallo inesperado");
                default -> entregados.add(para);
            }
            return null;
        }).when(mailSender).send(any(MimeMessage.class));

        CorreoServiceImpl servicio = new CorreoServiceImpl(mailSender, templateEngine, true,
                "no-reply@cfbd.co", "http://localhost:4200");

        servicio.enviar(List.of("uno@cfbd.co", "rechazado@cfbd.co", "inesperado@cfbd.co", "dos@cfbd.co",
                "mal formado@@", "tres@cfbd.co"), "Nueva solicitud", "solicitud-nueva", Map.of());

        assertThat(entregados).contains("uno@cfbd.co", "dos@cfbd.co", "tres@cfbd.co");
    }
}

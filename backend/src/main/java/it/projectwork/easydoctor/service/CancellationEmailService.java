package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.entity.Appointment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class CancellationEmailService {
    private static final Logger LOGGER = LoggerFactory.getLogger(CancellationEmailService.class);
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean enabled;
    private final String from;

    public CancellationEmailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                                    @Value("${app.mail.enabled:false}") boolean enabled,
                                    @Value("${app.mail.from:noreply@easydoctor.local}") String from) {
        this.mailSenderProvider = mailSenderProvider;
        this.enabled = enabled;
        this.from = from;
    }

    public void sendDoctorCancellation(Appointment appointment) {
        if (!enabled) return;
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            LOGGER.warn("Notifica email non inviata: SMTP non configurato");
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(appointment.getPatientEmail());
        message.setSubject("Easy Doctor - appuntamento annullato");
        message.setText("L'appuntamento " + appointment.getBookingCode() + " con "
                + appointment.getSlot().getDoctor().getName() + " del " + appointment.getSlot().getStartAt()
                + " è stato annullato. Motivazione: " + appointment.getCancellationReason());
        try {
            sender.send(message);
        } catch (MailException exception) {
            LOGGER.warn("Notifica email non inviata per {}: {}", appointment.getBookingCode(), exception.getMessage());
        }
    }
}

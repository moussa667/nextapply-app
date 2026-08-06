package com.nextapply.auth.service;

import com.nextapply.shared.mail.TransactionalEmailService;
import com.nextapply.users.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AuthNotificationService {

    private final String frontendBaseUrl;
    private final TransactionalEmailService transactionalEmailService;

    public AuthNotificationService(
            @Value("${app.frontend.base-url:http://localhost:4200}") String frontendBaseUrl,
            TransactionalEmailService transactionalEmailService
    ) {
        this.frontendBaseUrl = stripTrailingSlash(frontendBaseUrl);
        this.transactionalEmailService = transactionalEmailService;
    }

    public void sendEmailVerification(User user, String rawToken) {
        String link = frontendBaseUrl + "/verify-email?token=" + rawToken;
        transactionalEmailService.sendPlainText(
                user.getEmail(),
                "Verifie ton email sur NextApply",
                """
                        Bonjour %s,

                        Confirme ton adresse email pour activer proprement ton compte NextApply.

                        Lien de verification:
                        %s

                        Si tu n'es pas a l'origine de cette demande, tu peux ignorer cet email.
                        """.formatted(user.getFirstName(), link)
        );
    }

    public void sendPasswordReset(User user, String rawToken) {
        String link = frontendBaseUrl + "/reset-password?token=" + rawToken;
        transactionalEmailService.sendPlainText(
                user.getEmail(),
                "Reinitialisation du mot de passe NextApply",
                """
                        Bonjour %s,

                        Une demande de reinitialisation du mot de passe a ete recue pour ton compte NextApply.

                        Lien de reinitialisation:
                        %s

                        Si tu n'es pas a l'origine de cette demande, tu peux ignorer cet email.
                        """.formatted(user.getFirstName(), link)
        );
    }

    private String stripTrailingSlash(String value) {
        if (value.endsWith("/")) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }
}

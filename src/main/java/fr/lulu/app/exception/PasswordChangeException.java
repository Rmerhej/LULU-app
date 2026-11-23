package fr.lulu.app.exception;

/** Changement de mot de passe refusé : le message est affiché tel quel à l'utilisatrice. */
public class PasswordChangeException extends RuntimeException {

    public PasswordChangeException(String message) {
        super(message);
    }
}

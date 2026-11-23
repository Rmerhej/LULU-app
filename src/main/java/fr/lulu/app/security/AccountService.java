package fr.lulu.app.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import fr.lulu.app.exception.PasswordChangeException;

/**
 * Compte unique de l'application (identifiant défini dans .env).
 * Le mot de passe HACHÉ est conservé en base : au premier démarrage il est créé à partir de APP_PASSWORD,
 * puis la page « Mon compte » permet de le changer (APP_PASSWORD n'est alors plus utilisé).
 */
@Service
public class AccountService implements UserDetailsService {

    static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt ne lit que les 72 premiers caractères. */
    static final int MAX_PASSWORD_LENGTH = 72;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String initialPassword;

    public AccountService(JdbcTemplate jdbc,
                          PasswordEncoder passwordEncoder,
                          @Value("${lulu.security.username}") String username,
                          @Value("${lulu.security.password:}") String initialPassword) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.initialPassword = initialPassword;
        if (initialPassword == null || initialPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "APP_PASSWORD absent ou trop court (" + MIN_PASSWORD_LENGTH
                            + " caractères minimum) : ajoutez-le dans le fichier .env, puis relancez l'application.");
        }
    }

    @Override
    public UserDetails loadUserByUsername(String name) throws UsernameNotFoundException {
        if (!username.equals(name)) {
            throw new UsernameNotFoundException("Utilisateur inconnu");
        }
        String hash = findHash();
        if (hash == null) {
            // Premier démarrage : on crée la ligne à partir de APP_PASSWORD
            try {
                jdbc.update("insert into identifiants (username, mot_de_passe) values (?, ?)",
                        username, passwordEncoder.encode(initialPassword));
            } catch (DuplicateKeyException dejaCree) {
                // Deux requêtes en même temps : l'autre a créé la ligne, on la relit simplement
            }
            hash = findHash();
        }
        return User.withUsername(username).password(hash).roles("USER").build();
    }

    /**
     * Change le mot de passe. Les cookies « Rester connectée » déjà émis sont invalidés
     * (la session en cours, elle, reste ouverte).
     */
    public void changePassword(String current, String newPassword, String confirmation) {
        String hash = loadUserByUsername(username).getPassword();
        if (current == null || !passwordEncoder.matches(current, hash)) {
            throw new PasswordChangeException("Le mot de passe actuel est incorrect.");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH
                || newPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new PasswordChangeException("Le nouveau mot de passe doit contenir entre "
                    + MIN_PASSWORD_LENGTH + " et " + MAX_PASSWORD_LENGTH + " caractères.");
        }
        if (!newPassword.equals(confirmation)) {
            throw new PasswordChangeException("Les deux nouveaux mots de passe ne sont pas identiques.");
        }
        if (passwordEncoder.matches(newPassword, hash)) {
            throw new PasswordChangeException("Le nouveau mot de passe doit être différent de l'ancien.");
        }
        jdbc.update("update identifiants set mot_de_passe = ?, modifie_le = current_timestamp where username = ?",
                passwordEncoder.encode(newPassword), username);
        jdbc.update("delete from persistent_logins where username = ?", username);
    }

    private String findHash() {
        List<String> rows = jdbc.queryForList(
                "select mot_de_passe from identifiants where username = ?", String.class, username);
        return rows.isEmpty() ? null : rows.get(0);
    }
}

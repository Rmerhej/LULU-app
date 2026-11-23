package fr.lulu.app.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * « Mon compte » : changer son mot de passe (stocké haché en base, créé depuis APP_PASSWORD au premier usage).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccountTest {

    private static final String NOUVEAU = "nouveau-mot-de-passe";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${lulu.security.username}")
    private String username;
    @Value("${lulu.security.password}")
    private String secret;

    /** Les autres tests se connectent avec le mot de passe du .env : on repart de zéro à chaque fois. */
    @AfterEach
    void reinitialiser() {
        jdbc.update("delete from identifiants where username = ?", username);
    }

    @Test
    void laPageEstProtegee() throws Exception {
        mockMvc.perform(get("/compte"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void laPageAfficheLIdentifiantEtLeFormulaire() throws Exception {
        mockMvc.perform(get("/compte").with(user(username)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Changer mon mot de passe")))
                .andExpect(content().string(containsString(username)))
                .andExpect(content().string(not(containsString(secret))));
    }

    @Test
    void lePremierUsageCreeLeMotDePasseHacheDepuisLeEnv() throws Exception {
        mockMvc.perform(formLogin().user(username).password(secret))
                .andExpect(authenticated());

        String hache = hashEnBase();
        assertFalse(hache.contains(secret), "le mot de passe ne doit jamais être stocké en clair");
        assertTrue(passwordEncoder.matches(secret, hache));
    }

    @Test
    void leMotDePasseChangeEtLeNouveauFonctionne() throws Exception {
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                        .param("actuel", secret)
                        .param("nouveau", NOUVEAU)
                        .param("confirmation", NOUVEAU))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/compte"))
                .andExpect(flash().attributeExists("successMessage"));

        String hache = hashEnBase();
        assertTrue(passwordEncoder.matches(NOUVEAU, hache));
        assertFalse(passwordEncoder.matches(secret, hache));

        mockMvc.perform(formLogin().user(username).password(NOUVEAU))
                .andExpect(authenticated());
    }

    @Test
    void leChangementInvalideLeMotDePasseDeBase() throws Exception {
        // Mauvais mot de passe actuel
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                        .param("actuel", "pas-le-bon-mot-de-passe")
                        .param("nouveau", NOUVEAU).param("confirmation", NOUVEAU))
                .andExpect(flash().attributeExists("errorMessage"));
        // Nouveau trop court
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                        .param("actuel", secret)
                        .param("nouveau", "court").param("confirmation", "court"))
                .andExpect(flash().attributeExists("errorMessage"));
        // Confirmation différente
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                        .param("actuel", secret)
                        .param("nouveau", NOUVEAU).param("confirmation", "un-autre-mot-de-passe"))
                .andExpect(flash().attributeExists("errorMessage"));
        // Identique à l'ancien
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                        .param("actuel", secret)
                        .param("nouveau", secret).param("confirmation", secret))
                .andExpect(flash().attributeExists("errorMessage"));

        assertTrue(passwordEncoder.matches(secret, hashEnBase()), "le mot de passe n'a pas dû changer");
    }

    @Test
    void leChangementInvalideLesCookiesResterConnectee() throws Exception {
        jdbc.update("insert into persistent_logins (username, series, token, last_used) "
                + "values (?, 'serie-test', 'jeton-test', current_timestamp)", username);

        mockMvc.perform(post("/compte/mot-de-passe").with(user(username)).with(csrf())
                .param("actuel", secret)
                .param("nouveau", NOUVEAU).param("confirmation", NOUVEAU));

        Integer restants = jdbc.queryForObject(
                "select count(*) from persistent_logins where username = ?", Integer.class, username);
        assertEquals(0, restants);
    }

    @Test
    void lePostSansJetonCsrfEstRefuse() throws Exception {
        mockMvc.perform(post("/compte/mot-de-passe").with(user(username))
                        .param("actuel", secret).param("nouveau", NOUVEAU).param("confirmation", NOUVEAU))
                .andExpect(status().isForbidden());
    }

    private String hashEnBase() {
        return jdbc.queryForObject("select mot_de_passe from identifiants where username = ?",
                String.class, username);
    }
}

-- Tests (H2) : table des jetons "Rester connectée" (en production, Flyway V2 la crée)
CREATE TABLE IF NOT EXISTS persistent_logins (
    username  VARCHAR(64) NOT NULL,
    series    VARCHAR(64) PRIMARY KEY,
    token     VARCHAR(64) NOT NULL,
    last_used TIMESTAMP   NOT NULL
);

-- Tests (H2) : mot de passe modifiable (en production, Flyway V3 la crée)
CREATE TABLE IF NOT EXISTS identifiants (
    username      VARCHAR(64)  PRIMARY KEY,
    mot_de_passe  VARCHAR(100) NOT NULL,
    modifie_le    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Mot de passe modifiable depuis l'application (page « Mon compte »).
-- Seul le mot de passe HACHÉ est stocké. Au tout premier démarrage, la ligne est créée
-- à partir de APP_PASSWORD (.env) ; ensuite, c'est cette table qui fait foi.
CREATE TABLE identifiants (
    username      VARCHAR(64)  PRIMARY KEY,
    mot_de_passe  VARCHAR(100) NOT NULL,
    modifie_le    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

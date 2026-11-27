package ds;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

final class Config {
    private final Properties valeurs;
    final Path dossier;
    Config(Path dossier, Properties valeurs) {
        this.dossier = dossier;
        this.valeurs = valeurs;
    }
    static Config charger() throws IOException {
        Path fichier = Path.of("application.properties").toAbsolutePath();
        Properties p = new Properties();
        try (Reader lecteur = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            p.load(lecteur);
        }
        return new Config(fichier.getParent(), p);
    }
    String lire(String cle) {
        String valeur = valeurs.getProperty(cle);
        if (valeur == null || valeur.isBlank()) throw new IllegalArgumentException("Configuration manquante : " + cle);
        return valeur;
    }
    int port() { return Integer.parseInt(lire("server.port")); }
}

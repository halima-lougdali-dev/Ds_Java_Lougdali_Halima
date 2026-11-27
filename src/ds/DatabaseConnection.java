package ds;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.h2.tools.RunScript;

final class DatabaseConnection {
    private static final SecureRandom ALEATOIRE = new SecureRandom();
    private final Config config;
    DatabaseConnection(Config config) { this.config = config; }

    Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(config.lire("db.url"), config.lire("db.user"), config.lire("db.password"));
    }
    void initialiser(Connection c) throws IOException, SQLException, GeneralSecurityException {
        try (InputStream sql = Objects.requireNonNull(getClass().getResourceAsStream("/database/schema.sql"));
             Reader lecteur = new InputStreamReader(sql, StandardCharsets.UTF_8)) {
            RunScript.execute(c, lecteur);
        }
        c.setAutoCommit(false);
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM Utilisateur")) {
            r.next();
            if (r.getInt(1) == 0) {
                insererCompte(c, "admin", "Administrateur", "ADMIN");
                insererCompte(c, "user1", "Amina", "UTILISATEUR");
                insererCompte(c, "user2", "Yassine", "UTILISATEUR");
                try (Statement salles = c.createStatement()) {
                    salles.executeUpdate("INSERT INTO Salle(nom,type,capacite,disponible) VALUES "
                        + "('A101','Cours',40,TRUE),('B202','TP',24,TRUE),('Amphi','Conférence',120,TRUE)");
                }
            }
            c.commit();
        } catch (SQLException | GeneralSecurityException | RuntimeException e) {
            c.rollback();
            throw e;
        } finally { c.setAutoCommit(true); }
    }
    private void insererCompte(Connection c, String prefixe, String nom, String role)
            throws SQLException, GeneralSecurityException {
        byte[] sel = new byte[16];
        ALEATOIRE.nextBytes(sel);
        Base64.Encoder b64 = Base64.getEncoder();
        String empreinte = b64.encodeToString(sel) + "." + b64.encodeToString(
            deriver(config.lire(prefixe + ".password"), sel));
        try (PreparedStatement p = c.prepareStatement(
                 "INSERT INTO Utilisateur(nom,email,motDePasse,role) VALUES(?,?,?,?)")) {
            p.setString(1, nom);
            p.setString(2, config.lire(prefixe + ".email").strip().toLowerCase(Locale.ROOT));
            p.setString(3, empreinte);
            p.setString(4, role);
            p.executeUpdate();
        }
    }
    static boolean verifier(String motDePasse, String empreinte) throws GeneralSecurityException {
        String[] parties = empreinte.split("\\.");
        Base64.Decoder b64 = Base64.getDecoder();
        return MessageDigest.isEqual(b64.decode(parties[1]), deriver(motDePasse, b64.decode(parties[0])));
    }
    private static byte[] deriver(String mdp, byte[] sel) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(mdp.toCharArray(), sel, 120000, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
}

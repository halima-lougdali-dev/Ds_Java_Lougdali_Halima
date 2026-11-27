package ds;

import java.security.GeneralSecurityException;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import ds.Modeles.*;
import ds.Request.Action;

final class ReservationDAO {
    private final DatabaseConnection base;
    ReservationDAO(DatabaseConnection base) { this.base = base; }

    Utilisateur authentifier(String email, String mdp) throws SQLException, GeneralSecurityException {
        try (Connection c = base.ouvrir();
             PreparedStatement p = c.prepareStatement("SELECT * FROM Utilisateur WHERE email=?")) {
            p.setString(1, email.strip().toLowerCase(Locale.ROOT));
            try (ResultSet r = p.executeQuery()) {
                if (r.next() && DatabaseConnection.verifier(mdp, r.getString("motDePasse"))) {
                    return new Utilisateur(r.getInt("id"), r.getString("nom"), r.getString("email"), r.getString("role"));
                }
            }
        }
        throw new IllegalArgumentException("E-mail ou mot de passe incorrect.");
    }
    Salle[] salles(Connection c) throws SQLException {
        List<Salle> liste = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT * FROM Salle ORDER BY nom")) {
            while (r.next()) liste.add(new Salle(r.getInt("id"), r.getString("nom"), r.getString("type"),
                                                r.getInt("capacite"), r.getBoolean("disponible")));
        }
        return liste.toArray(Salle[]::new);
    }
    Reservation[] reservations(Connection c, Utilisateur u) throws SQLException {
        String sql = """
            SELECT r.id,r.idUtilisateur,u.nom,r.idSalle,COALESCE(s.nom,r.nomSalleArchivee) AS nomSalle,
                   r.date,r.heureDebut,r.heureFin,r.motif,r.statut
            FROM Reservation r JOIN Utilisateur u ON u.id=r.idUtilisateur LEFT JOIN Salle s ON s.id=r.idSalle
            WHERE (? OR r.idUtilisateur=?) ORDER BY r.date DESC,r.heureDebut,nomSalle,r.id
            """;
        List<Reservation> liste = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setBoolean(1, u.admin());
            p.setInt(2, u.id());
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    liste.add(new Reservation(r.getInt(1), r.getInt(2), r.getString(3), r.getInt(4), r.getString(5),
                        r.getString(6), r.getString(7).substring(0, 5), r.getString(8).substring(0, 5),
                        r.getString(9), r.getString(10)));
                }
            }
        }
        return liste.toArray(Reservation[]::new);
    }
    Response consulter(Utilisateur u) throws SQLException {
        try (Connection c = base.ouvrir()) {
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setAutoCommit(false);
            Response resultat = new Response(true, "Données actualisées.", u, salles(c), reservations(c, u));
            c.commit();
            return resultat;
        }
    }
    void reserver(Utilisateur u, String[] a, boolean modification) throws SQLException {
        int i = modification ? 1 : 0;
        int salle = entier(a[i]);
        LocalDate date;
        LocalTime debut, fin;
        try {
            date = LocalDate.parse(a[i + 1]);
            debut = LocalTime.parse(a[i + 2]);
            fin = LocalTime.parse(a[i + 3]);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Utilisez AAAA-MM-JJ pour la date et HH:mm pour les heures.");
        }
        if (!modification && date.isBefore(LocalDate.now()))
            throw new IllegalArgumentException("Choisissez aujourd’hui ou une date à venir.");
        if (!debut.isBefore(fin) || debut.getSecond() != 0 || fin.getSecond() != 0
            || debut.getNano() != 0 || fin.getNano() != 0)
            throw new IllegalArgumentException("Indiquez un début avant la fin, à la minute près.");
        String motif = texte(a[i + 4], 250, "Motif");
        try (Connection c = base.ouvrir()) {
            c.setAutoCommit(false);
            try {
                // La disponibilité et son éventuelle modification par l'admin sont sérialisées sur la même salle.
                try (PreparedStatement p = c.prepareStatement("SELECT disponible FROM Salle WHERE id=? FOR UPDATE")) {
                    p.setInt(1, salle);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next() || !r.getBoolean(1)) throw new IllegalArgumentException("Salle indisponible.");
                    }
                }
                if (modification) {
                    verifierLigne(executer(c, "UPDATE Reservation SET idSalle=?,date=?,heureDebut=?,heureFin=?,motif=? "
                        + "WHERE id=? AND (idUtilisateur=? OR ?) AND statut='ACTIVE' AND (date=? OR ? >= CURRENT_DATE)",
                        salle, date, debut, fin, motif, entier(a[0]), u.id(), u.admin(), date, date));
                } else {
                    executer(c, "INSERT INTO Reservation(idUtilisateur,idSalle,date,heureDebut,heureFin,motif,statut) "
                        + "VALUES(?,?,?,?,?,?,'ACTIVE')", u.id(), salle, date, debut, fin, motif);
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }
    void retirer(Utilisateur u, int id, boolean supprimer) throws SQLException {
        String sql = supprimer ? "DELETE FROM Reservation WHERE id=?"
            : "UPDATE Reservation SET statut='ANNULEE' WHERE id=? AND statut='ACTIVE'";
        try (Connection c = base.ouvrir()) {
            verifierLigne(executer(c, sql + " AND (idUtilisateur=? OR ?)", id, u.id(), u.admin()));
        }
    }
    void gererSalle(Utilisateur u, Action action, String[] a) throws SQLException {
        if (!u.admin()) throw new IllegalArgumentException("Droits administrateur requis.");
        try (Connection c = base.ouvrir()) {
            if (action == Action.SUPPRIMER_SALLE) {
                supprimerSalle(c, entier(a[0]));
                return;
            }
            boolean modifier = action == Action.MODIFIER_SALLE;
            int i = modifier ? 1 : 0;
            String nom = texte(a[i], 100, "Nom"), type = texte(a[i + 1], 80, "Type");
            int capacite = entier(a[i + 2]);
            if (!Set.of("true", "false").contains(a[i + 3])) throw new IllegalArgumentException("Disponibilité incorrecte.");
            boolean disponible = Boolean.parseBoolean(a[i + 3]);
            if (modifier) {
                verifierLigne(executer(c, "UPDATE Salle SET nom=?,type=?,capacite=?,disponible=? WHERE id=?",
                    nom, type, capacite, disponible, entier(a[0])));
            } else {
                executer(c, "INSERT INTO Salle(nom,type,capacite,disponible) VALUES(?,?,?,?)", nom, type, capacite, disponible);
            }
        }
    }
    private static void supprimerSalle(Connection c, int id) throws SQLException {
        c.setAutoCommit(false);
        try {
            String nom;
            // Le même verrou est pris lors d'une réservation de cette salle.
            try (PreparedStatement p = c.prepareStatement("SELECT nom FROM Salle WHERE id=? FOR UPDATE")) {
                p.setInt(1, id);
                try (ResultSet r = p.executeQuery()) {
                    if (!r.next()) throw new IllegalArgumentException("Cette salle a déjà été supprimée.");
                    nom = r.getString(1);
                }
            }
            executer(c, "UPDATE Reservation SET statut='ANNULEE', nomSalleArchivee=?, idSalle=NULL WHERE idSalle=?", nom, id);
            executer(c, "DELETE FROM Salle WHERE id=?", id);
            c.commit();
        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }
    private static int executer(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p.executeUpdate();
        }
    }
    static int entier(String s) {
        try {
            int n = Integer.parseInt(s);
            if (n > 0) return n;
        } catch (NumberFormatException ignore) { }
        throw new IllegalArgumentException("Un entier strictement positif est attendu.");
    }
    private static String texte(String s, int limite, String champ) {
        if (s.isBlank() || s.strip().length() > limite)
            throw new IllegalArgumentException(champ + " obligatoire, " + limite + " caractères maximum.");
        return s.strip();
    }
    private static void verifierLigne(int n) {
        if (n == 0) throw new IllegalArgumentException("Élément introuvable, non modifiable ou accès refusé.");
    }
}

package ds;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import ds.Modeles.*;
import static ds.Request.Action.*;

/** Tests d'intégration via les vraies sockets, plus une écriture JDBC directe. */
final class Validation {
    private static void verifier(boolean condition, String erreur) {
        if (!condition) throw new IllegalStateException(erreur);
    }
    private static Response appel(ReservationClient client, Request.Action action, String... args) throws IOException {
        return client.envoyer(new Request(action, args));
    }
    private static Response ok(ReservationClient client, Request.Action action, String... args) throws IOException {
        Response rep = appel(client, action, args);
        verifier(rep.succes(), action + " : " + rep.message());
        return rep;
    }
    private static void refus(ReservationClient client, Request.Action action, String... args) throws IOException {
        verifier(!appel(client, action, args).succes(), action + " devait être refusé.");
    }
    private static void connexion(ReservationClient c, Config cfg, String prefixe) throws IOException {
        ok(c, CONNEXION, cfg.lire(prefixe + ".email"), cfg.lire(prefixe + ".password"));
    }
    static void executer(Config origine) throws Exception {
        Path dossier = Files.createTempDirectory("reservation-tests-");
        System.out.println("Base de test et fichiers : " + dossier);
        Properties p = new Properties();
        p.setProperty("server.host", "127.0.0.1");
        p.setProperty("server.port", "0");
        p.setProperty("db.url", "jdbc:h2:file:" + dossier.resolve("ReservationDB").toAbsolutePath());
        for (String cle : List.of("db.user", "db.password", "admin.email", "admin.password",
                "user1.email", "user1.password", "user2.email", "user2.password"))
            p.setProperty(cle, origine.lire(cle));
        Config cfg = new Config(dossier, p);
        ExecutorService threads = Executors.newFixedThreadPool(3);
        try (ReservationServer serveur = new ReservationServer(cfg)) {
            Future<?> ecoute = threads.submit(() -> { serveur.servir(); return null; });
            try (ReservationClient admin = client(serveur); ReservationClient a = client(serveur);
                 ReservationClient b = client(serveur)) {
                refus(a, CONSULTER);
                refus(a, CONNEXION, cfg.lire("user1.email"), "incorrect");
                connexion(admin, cfg, "admin");
                connexion(a, cfg, "user1");
                connexion(b, cfg, "user2");
                System.out.println("OK   Authentification et trois sessions TCP simultanées");
                refus(a, AJOUTER_SALLE, "Test", "TP", "20", "true");
                ok(admin, AJOUTER_SALLE, "Test", "TP", "20", "true");
                String salle = "" + Arrays.stream(ok(a, CONSULTER).salles()).filter(s -> s.nom().equals("Test"))
                    .findFirst().orElseThrow().id();
                ok(admin, MODIFIER_SALLE, salle, "Test", "TD", "32", "false");
                refus(a, AJOUTER, salle, "2030-01-15", "09:00", "10:00", "TP");
                ok(admin, MODIFIER_SALLE, salle, "Test", "TD", "32", "true");
                System.out.println("OK   Droits administrateur, modification et disponibilité des salles");

                refus(a, AJOUTER, salle, java.time.LocalDate.now().minusDays(1).toString(), "09:00", "10:00", "Date passée");
                String jour = java.time.LocalDate.now().plusDays(7).toString();
                CyclicBarrier depart = new CyclicBarrier(2);
                Future<Response> ra = threads.submit(() -> {
                    depart.await(5, TimeUnit.SECONDS);
                    return appel(a, AJOUTER, salle, jour, "09:00", "10:00", "Cours A");
                });
                Future<Response> rb = threads.submit(() -> {
                    depart.await(5, TimeUnit.SECONDS);
                    return appel(b, AJOUTER, salle, jour, "09:30", "10:30", "Cours B");
                });
                Response un = ra.get(15, TimeUnit.SECONDS), deux = rb.get(15, TimeUnit.SECONDS);
                verifier(un.succes() != deux.succes(), "Une seule réservation doit réussir : " + un + " / " + deux);
                verifier((un.succes() ? deux : un).message().contains("indisponible"), "Motif du refus incorrect.");
                ReservationClient gagnant = un.succes() ? a : b, autre = un.succes() ? b : a;
                Reservation[] avant = ok(admin, CONSULTER).reservations();
                verifier(avant.length == 1, "Une seule réservation attendue en base.");
                Reservation r = avant[0];
                String id = "" + r.id();
                verifier(ok(autre, CONSULTER).reservations().length == 0, "Visibilité incorrecte.");
                refus(autre, MODIFIER, id, salle, jour, "12:00", "13:00", "Interdit");
                refus(autre, ANNULER, id);
                refus(autre, SUPPRIMER, id);
                refus(autre, SUPPRIMER_SALLE, salle);
                verifierContrainte(cfg, r);
                System.out.println("OK   Chevauchement concurrent, refus explicite et contrainte JDBC directe");

                ok(autre, AJOUTER, salle, jour, r.fin(), "11:30", "Créneau contigu");
                refus(gagnant, MODIFIER, id, salle, jour, "11:00", "12:00", "Conflit");
                Reservation relue = ok(gagnant, CONSULTER).reservations()[0];
                verifier(relue.equals(r), "Une modification refusée a changé la réservation.");
                verifierContrainte(cfg, r);
                String motif = "Atelier ; \"JDBC\"";
                ok(gagnant, MODIFIER, id, salle, jour, "13:00", "14:00", motif);
                ok(autre, AJOUTER, salle, jour, r.debut(), r.fin(), "Créneau libéré");
                refus(gagnant, AJOUTER, salle, jour, "15:30", "15:00", "Invalide");
                ok(gagnant, ANNULER, id);
                ok(autre, AJOUTER, salle, jour, "13:00", "14:00", "Après annulation");
                verifier(ok(gagnant, CONSULTER).reservations()[0].statut().equals("ANNULEE"), "Statut incorrect.");
                System.out.println("OK   Créneaux contigus, modification atomique, annulation et contrôles de propriété");

                refus(gagnant, RELIRE);
                ok(gagnant, EXPORTER_CSV);
                ok(gagnant, SAUVEGARDER);
                Path csv = dossier.resolve("exports/reservations-" + r.idUtilisateur() + ".csv");
                verifier(Files.readString(csv).contains("\"Atelier ; \"\"JDBC\"\"\""), "Échappement CSV incorrect.");
                ok(gagnant, SUPPRIMER, id);
                verifier(ok(gagnant, CONSULTER).reservations().length == 0, "Suppression sans effet.");
                Reservation[] archive = ok(gagnant, RELIRE).reservations();
                verifier(archive.length == 1 && archive[0].motif().equals(motif), "Relecture binaire incorrecte.");
                Reservation[] avantSuppression = ok(autre, CONSULTER).reservations();
                ok(autre, ANNULER, "" + avantSuppression[0].id());
                ok(admin, SUPPRIMER_SALLE, salle);
                verifier(Arrays.stream(ok(admin, CONSULTER).salles()).noneMatch(s -> ("" + s.id()).equals(salle)),
                    "La salle supprimée reste visible.");
                refus(autre, AJOUTER, salle, jour, "09:00", "10:00", "Salle supprimée");
                Reservation[] historique = ok(autre, CONSULTER).reservations();
                verifier(historique.length == avantSuppression.length && Arrays.stream(historique)
                    .allMatch(item -> item.statut().equals("ANNULEE") && item.salle().equals("Test")),
                    "Les réservations liées à la salle doivent rester dans l’historique.");
                ok(admin, AJOUTER_SALLE, "Test", "Cours", "15", "true");
                Salle nouvelle = Arrays.stream(ok(admin, CONSULTER).salles()).filter(s -> s.nom().equals("Test"))
                    .findFirst().orElseThrow();
                verifier(!salle.equals("" + nouvelle.id()), "La nouvelle salle doit avoir son propre identifiant.");
                ok(admin, SUPPRIMER_SALLE, "" + nouvelle.id());
                System.out.println("OK   Suppression des salles libres et réservées avec conservation de l’historique");
                String journal = Files.readString(dossier.resolve("logs.txt"));
                verifier(journal.contains("AJOUTER\tREFUS") && journal.contains("EXPORTER_CSV\tOK")
                    && !journal.contains(cfg.lire("admin.password")), "Journal incorrect.");
                System.out.println("OK   Suppressions, logs.txt, export CSV et relecture de la sauvegarde");
                serveur.close();
                ecoute.get(5, TimeUnit.SECONDS);
                try {
                    appel(a, CONSULTER);
                    throw new IllegalStateException("La coupure du serveur devait être détectée.");
                } catch (IOException attendu) { System.out.println("OK   Perte du serveur détectée par le client"); }
            }
        } finally { threads.shutdownNow(); }
        ValidationSwing.executer(cfg);
        System.out.println("Tous les tests ont réussi.");
    }
    private static ReservationClient client(ReservationServer serveur) throws IOException {
        return new ReservationClient("127.0.0.1", serveur.port());
    }
    private static void verifierContrainte(Config cfg, Reservation r) throws SQLException {
        String sql = """
            INSERT INTO Reservation(idUtilisateur,idSalle,date,heureDebut,heureFin,motif,statut)
            SELECT idUtilisateur,idSalle,date,heureDebut,heureFin,'Essai JDBC','ACTIVE' FROM Reservation WHERE id=?
            """;
        try (Connection c = new DatabaseConnection(cfg).ouvrir(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, r.id());
            try {
                p.executeUpdate();
                throw new IllegalStateException("La base a accepté un créneau occupé.");
            } catch (SQLException attendu) {
                verifier(attendu.getMessage().contains("CRENEAU_OCCUPE"), "Refus JDBC inattendu : " + attendu);
            }
        }
    }
}

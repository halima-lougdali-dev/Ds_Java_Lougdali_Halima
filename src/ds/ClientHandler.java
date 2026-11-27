package ds;

import java.io.*;
import java.net.*;
import java.nio.file.NoSuchFileException;
import java.sql.*;
import ds.Modeles.*;
import ds.Request.Action;

final class ClientHandler implements Runnable {
    private static final System.Logger JOURNAL = System.getLogger(ClientHandler.class.getName());
    private final Socket socket;
    private final DatabaseConnection base;
    private final ReservationDAO dao;
    private final Fichiers fichiers;
    private Utilisateur utilisateur;

    ClientHandler(Socket socket, DatabaseConnection base, Fichiers fichiers) {
        this.socket = socket;
        this.base = base;
        this.dao = new ReservationDAO(base);
        this.fichiers = fichiers;
    }
    @Override public void run() {
        try (socket; ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
            out.flush();
            try (ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
                Flux.filtrer(in, "ds.Request;ds.Request$Action;java.lang.Enum");
                while (in.readObject() instanceof Request req) {
                    Response rep = traiter(req);
                    String nom = utilisateur == null ? "anonyme" : utilisateur.email();
                    if (req.action() == Action.CONNEXION && req.arguments().length == 2) nom = req.arguments()[0];
                    fichiers.journaliser(nom, req.action().name(), rep);
                    Flux.envoyer(out, rep);
                }
            }
        } catch (EOFException | SocketException fin) {
            JOURNAL.log(System.Logger.Level.DEBUG, "Fin de la connexion client : {0}", fin.getMessage());
        } catch (IOException | ClassNotFoundException e) {
            JOURNAL.log(System.Logger.Level.WARNING, "Connexion interrompue : {0}", e.getMessage());
        }    }
    private Response traiter(Request req) {
        try {
            String[] a = req.arguments();
            Action action = req.action();
            if (action == Action.CONNEXION) {
                utilisateur = null;
                longueur(a, 2);
                utilisateur = dao.authentifier(a[0], a[1]);
                return new Response(true, "Connexion réussie.", utilisateur, null, null);
            }
            if (utilisateur == null) return Response.erreur("Authentification requise.");
            int attendu = switch (action) {
                case CONSULTER, EXPORTER_CSV, SAUVEGARDER, RELIRE -> 0;
                case ANNULER, SUPPRIMER, SUPPRIMER_SALLE -> 1;
                case AJOUTER_SALLE -> 4;
                case AJOUTER, MODIFIER_SALLE -> 5;
                case MODIFIER -> 6;
                default -> throw new IllegalArgumentException("Action inconnue.");
            };
            longueur(a, attendu);
            switch (action) {
                case CONSULTER -> { return dao.consulter(utilisateur); }
                case AJOUTER, MODIFIER -> dao.reserver(utilisateur, a, action == Action.MODIFIER);
                case ANNULER, SUPPRIMER -> dao.retirer(utilisateur, ReservationDAO.entier(a[0]), action == Action.SUPPRIMER);
                case AJOUTER_SALLE, MODIFIER_SALLE, SUPPRIMER_SALLE -> dao.gererSalle(utilisateur, action, a);
                case EXPORTER_CSV, SAUVEGARDER -> {
                    Reservation[] liste;
                    try (Connection c = base.ouvrir()) { liste = dao.reservations(c, utilisateur); }
                    var chemin = fichiers.ecrire(utilisateur, liste, action == Action.EXPORTER_CSV);
                    return Response.ok("Fichier sur le serveur : " + chemin);
                }
                case RELIRE -> {
                    return new Response(true, "Sauvegarde relue.", null, null, fichiers.relire(utilisateur));
                }
                default -> throw new IllegalArgumentException("Action inconnue.");
            }
            return Response.ok("Opération effectuée.");
        } catch (IllegalArgumentException e) { return Response.erreur(e.getMessage()); }
        catch (NoSuchFileException e) {
            JOURNAL.log(System.Logger.Level.DEBUG, "Sauvegarde introuvable : {0}", e.getFile());
            return Response.erreur("Aucune sauvegarde binaire pour ce compte.");
        }
        catch (SQLException e) {
            if (e.getMessage().contains("CRENEAU_OCCUPE"))
                return Response.erreur("Salle indisponible sur ce créneau.");
            if ("23505".equals(e.getSQLState())) return Response.erreur("Ce nom existe déjà.");
            JOURNAL.log(System.Logger.Level.ERROR, "Erreur JDBC : {0}", e.getSQLState());
            return Response.erreur("Échec de l’opération en base.");
        } catch (Exception e) {
            JOURNAL.log(System.Logger.Level.ERROR, "Erreur serveur : {0}", e.getClass().getSimpleName());
            return Response.erreur("Échec de l’opération sur le serveur.");
        }
    }
    private static void longueur(String[] args, int attendu) {
        if (args.length != attendu) throw new IllegalArgumentException("Nombre de paramètres incorrect.");
    }
}

package ds;

import java.awt.*;
import java.time.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.swing.*;
import static ds.Request.Action.*;

/** Exerce les boutons et les champs sur le thread Swing, avec un serveur de test réel. */
final class ValidationSwing {
    static void executer(Config cfg) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("Swing ignoré : environnement sans affichage.");
            return;
        }
        ExecutorService service = Executors.newSingleThreadExecutor();
        try (ReservationServer serveur = new ReservationServer(cfg)) {
            service.submit(() -> { serveur.servir(); return null; });
            // Le serveur de test a reçu un port libre du système.
            java.util.Properties reseau = new java.util.Properties();
            reseau.setProperty("server.host", "127.0.0.1");
            reseau.setProperty("server.port", String.valueOf(serveur.port()));
            Fenetre fenetre = surSwing(() -> {
                Style.installer();
                Fenetre f = new Fenetre(new Config(cfg.dossier, reseau));
                f.pack(); // Crée les composants natifs sans ouvrir de fenêtre sur le bureau.
                return f;
            });
            try (ReservationClient c = new ReservationClient("127.0.0.1", serveur.port())) {
                verifier(c, CONNEXION, cfg.lire("user1.email"), cfg.lire("user1.password"));
                Modeles.Salle[] salles = verifier(c, CONSULTER).salles();
                LocalDate jour = LocalDate.now().plusDays(2);
                verifier(c, AJOUTER, "" + salles[0].id(), jour.toString(), "08:07", "09:00", "Examen de Java");
                surSwing(() -> {
                    trouver(fenetre, JTextField.class, t -> !(t instanceof JPasswordField)).setText(cfg.lire("user1.email"));
                    trouver(fenetre, JPasswordField.class, t -> true).setText(cfg.lire("user1.password"));
                    cliquer(fenetre, "Se connecter");
                    return null;
                });
                attendre(() -> elements(fenetre).anyMatch(e -> e instanceof JLabel l
                    && "Réservations actives : 1".equals(l.getAccessibleContext().getAccessibleName())));
                surSwing(() -> {
                    JTabbedPane onglets = trouver(fenetre, JTabbedPane.class, t -> true);
                    JTable planning = trouver(onglets.getSelectedComponent(), JTable.class, t -> true);
                    if (planning.getRowCount() != 1 || !ChampDate.FORMAT.format(jour).equals(planning.getValueAt(0, 0)))
                        throw new AssertionError("Date absente du planning.");
                    onglets.setSelectedIndex(1);
                    Component panneau = onglets.getSelectedComponent();
                    JTextField recherche = trouver(panneau, JTextField.class, t -> true);
                    JTable table = trouver(panneau, JTable.class, t -> true);
                    recherche.setText("inexistant");
                    if (table.getRowCount() != 0) throw new AssertionError("Filtre Swing sans effet.");
                    recherche.setText("examen");
                    if (table.getRowCount() != 1) throw new AssertionError("Réservation absente de la JTable.");
                    if (!ChampDate.FORMAT.format(jour).equals(table.getValueAt(0, 3)))
                        throw new AssertionError("Format de date inattendu.");
                    return null;
                });
                Modeles.Reservation existante = java.util.Arrays.stream(verifier(c, CONSULTER).reservations())
                    .filter(r -> r.motif().equals("Examen de Java")).findFirst().orElseThrow();
                Request demande = surSwing(() -> testerFormulaire(fenetre, salles, existante, jour));
                verifier(c, demande.action(), demande.arguments());
                System.out.println("OK   Calendrier français, contrôle des heures et modification à la minute près");
                serveur.close();
                surSwing(() -> { cliquer(fenetre, "Actualiser"); return null; });
                attendre(() -> elements(fenetre).anyMatch(e -> e instanceof JLabel l
                    && l.getText() != null && l.getText().contains("connexion perdue")));
                System.out.println("OK   Swing : connexion, tableau de bord, recherche et retour à la connexion après coupure");
            } finally { surSwing(() -> { fenetre.dispose(); return null; }); }
        } finally { service.shutdownNow(); }
    }
    private static Request testerFormulaire(Fenetre fenetre, Modeles.Salle[] salles, Modeles.Reservation r, LocalDate jour) {
        FormulaireReservation f = new FormulaireReservation(fenetre, salles, r);
        try {
            ChampDate date = trouver(f, ChampDate.class, t -> true);
            if (!jour.equals(date.valeur())) throw new AssertionError("Date initiale incorrecte.");
            LocalDate hier = LocalDate.now().minusDays(1);
            JPanel ancienMois = date.dessiner(YearMonth.from(hier));
            if (trouver(ancienMois, JButton.class, b -> ChampDate.FORMAT.format(hier)
                .equals(b.getAccessibleContext().getAccessibleName())).isEnabled())
                throw new AssertionError("La sélection d’une date passée est possible.");
            LocalDate cible = jour.plusMonths(1);
            JPanel calendrier = date.dessiner(YearMonth.from(cible));
            cliquer(calendrier, "" + cible.getDayOfMonth());
            JComboBox<?> fin = (JComboBox<?>) trouver(f, JLabel.class, l -> "Heure de fin".equals(l.getText())).getLabelFor();
            fin.getEditor().setItem("07:00");
            cliquer(f, "Enregistrer");
            trouver(f, JLabel.class, l -> "L’heure de fin doit être après le début.".equals(l.getText()));
            fin.getEditor().setItem("10:23");
            f.setLocation(-10000, -10000);
            SwingUtilities.invokeLater(() -> cliquer(f, "Enregistrer"));
            Request demande = f.saisir();
            if (demande == null || demande.action() != MODIFIER || !demande.arguments()[2].equals(cible.toString())
                || !demande.arguments()[3].equals("08:07") || !demande.arguments()[4].equals("10:23"))
                throw new AssertionError("La modification de date ou d’horaire est incorrecte.");
            return demande;
        } finally { f.dispose(); }
    }
    private static Response verifier(ReservationClient c, Request.Action action, String... args) throws Exception {
        Response rep = c.envoyer(new Request(action, args));
        if (!rep.succes()) throw new IllegalStateException(rep.message());
        return rep;
    }
    private static void cliquer(Component racine, String nom) {
        trouver(racine, JButton.class, b -> nom.equals(b.getText())).doClick();
    }
    private static <T> T trouver(Component racine, Class<T> type, Predicate<T> condition) {
        return elements(racine).filter(type::isInstance).map(type::cast).filter(condition).findFirst().orElseThrow();
    }
    private static Stream<Component> elements(Component racine) {
        Stream<Component> enfants = racine instanceof Container c
            ? java.util.Arrays.stream(c.getComponents()).flatMap(ValidationSwing::elements) : Stream.empty();
        return Stream.concat(Stream.of(racine), enfants);
    }
    private static <T> T surSwing(Callable<T> action) throws Exception {
        FutureTask<T> travail = new FutureTask<>(action);
        SwingUtilities.invokeLater(travail);
        return travail.get(10, TimeUnit.SECONDS);
    }
    private static void attendre(Callable<Boolean> condition) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < limite) {
            if (surSwing(condition)) return;
            Thread.sleep(40);
        }
        throw new IllegalStateException("Réponse attendue de Swing absente.");
    }
}

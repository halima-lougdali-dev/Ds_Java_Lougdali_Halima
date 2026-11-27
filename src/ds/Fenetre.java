package ds;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import ds.Modeles.*;
import ds.Request.Action;

/** Le thread Swing lit les champs et dessine. Les SwingWorker réalisent les échanges TCP. */
final class Fenetre extends JFrame {
    private final Config config;
    private ReservationClient client;
    private Utilisateur utilisateur;
    private Salle[] salles = {};
    private Reservation[] reservations = {};
    private boolean occupe;
    private final JLabel etat = new JLabel(" ");
    private final TableauDeBord bilan;
    private final JTextField email = new JTextField(24);
    private final JPasswordField motDePasse = new JPasswordField(24);
    private final JTextField recherche = new JTextField(18);
    private final DefaultTableModel modeleRes = modele(Reservation.colonnes());
    private final DefaultTableModel modeleSalles = modele("N°", "Nom", "Type", "Capacité", "En service");
    private final JTable tableRes = table(modeleRes), tableSalles = table(modeleSalles);
    private final JPanel contenu = new JPanel(new BorderLayout(10, 12));
    private final JTabbedPane onglets = new JTabbedPane();

    Fenetre(Config config) {
        super("Réservation de salles");
        this.config = config;
        bilan = new TableauDeBord(bouton("Nouvelle réservation", () -> editerReservation(null)),
            bouton("Voir les réservations", () -> onglets.setSelectedIndex(1)));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) { deconnecter(); }
        });
        contenu.setBorder(new EmptyBorder(14, 16, 12, 16));
        setContentPane(contenu);
        recherche.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filtrer(); }
            public void removeUpdate(DocumentEvent e) { filtrer(); }
            public void changedUpdate(DocumentEvent e) { filtrer(); }
        });
        afficherConnexion("Entrez vos identifiants.");
        setLocationRelativeTo(null);
    }
    private static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override public boolean isCellEditable(int l, int c) { return false; }
        };
    }
    private static JTable table(DefaultTableModel modele) {
        JTable table = new JTable(modele);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Style.table(table);
        return table;
    }
    private JButton bouton(String texte, Runnable action) {
        JButton bouton = new JButton(texte);
        Style.bouton(bouton, texte.equals("Se connecter") || texte.equals("Ajouter"));
        bouton.addActionListener(e -> { if (!occupe) action.run(); });
        return bouton;
    }
    private static JPanel barre(JComponent... composants) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 4));
        for (JComponent c : composants) p.add(c);
        return p;
    }
    private static JPanel formulaire(Object... champs) {
        JPanel p = new JPanel(new GridLayout(0, 2, 10, 8));
        for (int i = 0; i < champs.length; i += 2) {
            p.add(new JLabel((String) champs[i]));
            p.add((Component) champs[i + 1]);
        }
        return p;
    }
    private void afficherConnexion(String message) {
        utilisateur = null;
        contenu.removeAll();
        contenu.add(new JLabel("Connexion à ReservationDB"), BorderLayout.NORTH);
        JPanel centre = new JPanel(new GridBagLayout());
        JButton entrer = bouton("Se connecter", this::connecter);
        JPanel bloc = new JPanel(new BorderLayout(8, 12));
        bloc.add(formulaire("E-mail", email, "Mot de passe", motDePasse));
        bloc.add(barre(entrer), BorderLayout.SOUTH);
        centre.add(bloc);
        contenu.add(centre);
        contenu.add(etat, BorderLayout.SOUTH);
        etat.setText(message);
        getRootPane().setDefaultButton(entrer);
        setSize(530, 280);
        contenu.revalidate();
        contenu.repaint();
    }
    private void connecter() {
        String identifiant = email.getText().strip();
        String secret = new String(motDePasse.getPassword());
        motDePasse.setText("");
        travailler(() -> {
            deconnecter();
            client = new ReservationClient(config.lire("server.host"), config.port());
            Response rep = client.envoyer(new Request(Action.CONNEXION, identifiant, secret));
            if (!rep.succes()) { deconnecter(); return rep; }
            return client.envoyer(new Request(Action.CONSULTER));
        }, rep -> {
            utilisateur = rep.utilisateur();
            afficherGestion();
            remplir(rep);
        });
    }
    private void deconnecter() {
        if (client != null) {
            try { client.close(); } catch (IOException ignore) { }
            client = null;
        }
    }
    private void afficherGestion() {
        contenu.removeAll();
        onglets.removeAll();
        recherche.setText("");
        getRootPane().setDefaultButton(null);
        JPanel haut = new JPanel(new BorderLayout());
        JPanel identite = new JPanel(new GridLayout(0, 1, 0, 2));
        identite.add(Style.texte("Réservation de salles", 19, true, Style.ENCRE));
        identite.add(Style.texte(utilisateur.nom() + "  ·  " + (utilisateur.admin() ? "Administration" : "Espace utilisateur"),
            12, false, Style.SECONDAIRE));
        haut.add(identite, BorderLayout.WEST);
        haut.add(barre(bouton("Actualiser", this::actualiser), bouton("Se déconnecter", () -> {
            deconnecter(); afficherConnexion("Session fermée.");
        })), BorderLayout.EAST);
        contenu.add(haut, BorderLayout.NORTH);
        onglets.addTab("Tableau de bord", bilan);

        JPanel gestion = new JPanel(new BorderLayout());
        gestion.add(barre(new JLabel("Rechercher"), recherche), BorderLayout.NORTH);
        gestion.add(new JScrollPane(tableRes));
        JPanel outils = new JPanel(new GridLayout(0, 1));
        outils.add(barre(bouton("Ajouter", () -> editerReservation(null)),
            bouton("Modifier", () -> choisirReservation(this::editerReservation)),
            bouton("Annuler", () -> retirer(false)), bouton("Supprimer", () -> retirer(true))));
        outils.add(barre(bouton("Exporter CSV", () -> fichier(Action.EXPORTER_CSV)),
            bouton("Sauvegarder", () -> fichier(Action.SAUVEGARDER)),
            bouton("Relire la sauvegarde", () -> fichier(Action.RELIRE))));
        gestion.add(outils, BorderLayout.SOUTH);
        onglets.addTab(utilisateur.admin() ? "Toutes les réservations" : "Mes réservations", gestion);

        JPanel catalogue = new JPanel(new BorderLayout());
        catalogue.add(new JScrollPane(tableSalles));
        if (utilisateur.admin()) catalogue.add(barre(bouton("Ajouter une salle", () -> editerSalle(null)),
            bouton("Modifier la salle", () -> choisirSalle(this::editerSalle)),
            bouton("Supprimer la salle", () -> choisirSalle(s -> {
                if (confirmer("Supprimer la salle « " + s.nom() + " » ?\n"
                    + "Ses réservations actives seront annulées et resteront dans l’historique.")) {
                    travailler(() -> client.envoyer(new Request(Action.SUPPRIMER_SALLE, "" + s.id())),
                        rep -> actualiser("Salle « " + s.nom() + " » supprimée."));
                }
            }))), BorderLayout.SOUTH);
        onglets.addTab("Salles", catalogue);
        contenu.add(onglets);
        contenu.add(etat, BorderLayout.SOUTH);
        Rectangle ecran = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(990, ecran.width), Math.min(670, ecran.height));
        setLocationRelativeTo(null);
        contenu.revalidate();
        contenu.repaint();
    }
    private void actualiser() {
        actualiser("Données actualisées.");
    }
    private void actualiser(String message) {
        travailler(() -> client.envoyer(new Request(Action.CONSULTER)), rep -> {
            remplir(rep);
            etat.setText(message);
        });
    }
    private void remplir(Response rep) {
        salles = rep.salles();
        reservations = rep.reservations();
        modeleRes.setRowCount(0);
        for (Reservation r : reservations) modeleRes.addRow(ligneAffichee(r));
        triDates(tableRes);
        modeleSalles.setRowCount(0);
        for (Salle s : salles) modeleSalles.addRow(new Object[]{s.id(), s.nom(), s.type(), s.capacite(),
                                                              s.disponible() ? "Oui" : "Non"});
        bilan.remplir(salles, reservations, utilisateur.admin());
    }
    private static String[] ligneAffichee(Reservation r) {
        String[] ligne = r.ligne();
        ligne[3] = ChampDate.FORMAT.format(LocalDate.parse(r.date()));
        ligne[7] = r.statut().equals("ACTIVE") ? "Active" : "Annulée";
        return ligne;
    }
    private static void triDates(JTable table) {
        TableRowSorter<?> tri = (TableRowSorter<?>) table.getRowSorter();
        tri.setComparator(3, java.util.Comparator.comparing((String date) -> LocalDate.parse(date, ChampDate.FORMAT)));
    }
    private void filtrer() {
        TableRowSorter<?> tri = (TableRowSorter<?>) tableRes.getRowSorter();
        tri.setRowFilter(RowFilter.regexFilter("(?iu)" + Pattern.quote(recherche.getText().strip())));
    }
    private void choisirReservation(Consumer<Reservation> action) {
        int ligne = tableRes.getSelectedRow();
        if (ligne < 0) { etat.setText("Sélectionnez une réservation dans le tableau."); return; }
        action.accept(reservations[tableRes.convertRowIndexToModel(ligne)]);
    }
    private void choisirSalle(Consumer<Salle> action) {
        int ligne = tableSalles.getSelectedRow();
        if (ligne < 0) { etat.setText("Sélectionnez une salle dans le tableau."); return; }
        action.accept(salles[tableSalles.convertRowIndexToModel(ligne)]);
    }
    private boolean confirmer(String question) {
        return JOptionPane.showConfirmDialog(this, question, "Confirmation", JOptionPane.YES_NO_OPTION)
            == JOptionPane.YES_OPTION;
    }
    private void retirer(boolean supprimer) {
        choisirReservation(r -> {
            String verbe = supprimer ? "Supprimer définitivement" : "Annuler";
            if (confirmer(verbe + " la réservation n° " + r.id() + " ?"))
                modifier(new Request(supprimer ? Action.SUPPRIMER : Action.ANNULER, "" + r.id()));
        });
    }
    private void editerReservation(Reservation r) {
        if (r != null && !r.statut().equals("ACTIVE")) { etat.setText("Cette réservation est annulée."); return; }
        if (Arrays.stream(salles).noneMatch(Salle::disponible)) { etat.setText("Aucune salle en service."); return; }
        Request demande = new FormulaireReservation(this, salles, r).saisir();
        if (demande != null) modifier(demande);
    }
    private void editerSalle(Salle s) {
        JTextField nom = new JTextField(s == null ? "" : s.nom(), 18);
        JTextField type = new JTextField(s == null ? "Cours" : s.type());
        JSpinner capacite = new JSpinner(new SpinnerNumberModel(s == null ? 20 : s.capacite(), 1, Integer.MAX_VALUE, 1));
        JCheckBox disponible = new JCheckBox("Oui", s == null || s.disponible());
        JPanel p = formulaire("Nom", nom, "Type", type, "Capacité", capacite, "En service", disponible);
        if (JOptionPane.showConfirmDialog(this, p, "Salle", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        String places = capacite.getValue().toString(), service = "" + disponible.isSelected();
        if (s == null) modifier(new Request(Action.AJOUTER_SALLE, nom.getText(), type.getText(), places, service));
        else modifier(new Request(Action.MODIFIER_SALLE, "" + s.id(), nom.getText(), type.getText(), places, service));
    }
    private void modifier(Request req) {
        travailler(() -> client.envoyer(req), rep -> actualiser());
    }
    private void fichier(Action action) {
        travailler(() -> client.envoyer(new Request(action)), rep -> {
            if (action == Action.RELIRE) {
                DefaultTableModel sauvegarde = modele(Reservation.colonnes());
                for (Reservation r : rep.reservations()) sauvegarde.addRow(ligneAffichee(r));
                JTable archive = table(sauvegarde);
                triDates(archive);
                JScrollPane vue = new JScrollPane(archive);
                vue.setPreferredSize(new Dimension(720, 260));
                JOptionPane.showMessageDialog(this, vue, "Contenu de la sauvegarde", JOptionPane.PLAIN_MESSAGE);
            }
        });
    }
    private void travailler(Callable<Response> tache, Consumer<Response> succes) {
        if (occupe) return;
        occupe = true;
        etat.setText("Échange avec le serveur…");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Response, Void>() {
            protected Response doInBackground() throws Exception { return tache.call(); }
            protected void done() {
                occupe = false;
                setCursor(Cursor.getDefaultCursor());
                if (!isDisplayable()) { deconnecter(); return; }
                try {
                    Response rep = get();
                    etat.setText(rep.message());
                    if (rep.succes()) succes.accept(rep);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    etat.setText("Opération interrompue.");
                } catch (ExecutionException e) {
                    deconnecter();
                    afficherConnexion("Serveur inaccessible ou connexion perdue. Reconnectez-vous.");
                }
            }
        }.execute();
    }
}

package ds;

import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.*;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import ds.Modeles.*;

final class FormulaireReservation extends JDialog {
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("H:mm", Locale.FRANCE)
        .withResolverStyle(ResolverStyle.STRICT);
    private final JComboBox<Salle> salle = new JComboBox<>();
    private final ChampDate date;
    private final JComboBox<String> debut, fin;
    private final JTextField motif;
    private final Reservation existante;
    private final JLabel erreur = Style.texte(" ", 12, false, Style.ROUGE);
    private Request resultat;

    FormulaireReservation(JFrame parent, Salle[] salles, Reservation r) {
        super(parent, r == null ? "Nouvelle réservation" : "Modifier la réservation", true);
        existante = r;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        for (Salle s : salles) if (s.disponible()) {
            salle.addItem(s);
            if (r != null && r.idSalle() == s.id()) salle.setSelectedItem(s);
        }
        date = new ChampDate(r == null ? null : LocalDate.parse(r.date()));
        debut = horaires(r == null ? "09:00" : r.debut());
        fin = horaires(r == null ? "10:00" : r.fin());
        motif = new JTextField(r == null ? "" : r.motif(), 26);
        JPanel contenu = new JPanel(new BorderLayout(0, 15));
        contenu.setBorder(new EmptyBorder(18, 22, 16, 22));
        contenu.add(Style.texte(getTitle(), 20, true, Style.ENCRE), BorderLayout.NORTH);
        JPanel champs = new JPanel(new GridLayout(0, 1, 0, 9));
        champs.add(champ("Salle", salle));
        champs.add(champ("Date de réservation", date));
        JPanel heures = new JPanel(new GridLayout(1, 2, 12, 0));
        heures.add(champ("Heure de début", debut));
        heures.add(champ("Heure de fin", fin));
        champs.add(heures);
        champs.add(champ("Motif", motif));
        contenu.add(champs);
        JButton annuler = new JButton("Annuler"), sauver = new JButton("Enregistrer");
        Style.bouton(annuler, false);
        Style.bouton(sauver, true);
        annuler.addActionListener(e -> dispose());
        sauver.addActionListener(e -> valider());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 5, 0));
        actions.add(annuler);
        actions.add(sauver);
        JPanel bas = new JPanel(new BorderLayout(0, 9));
        bas.add(erreur, BorderLayout.NORTH);
        bas.add(actions);
        contenu.add(bas, BorderLayout.SOUTH);
        setContentPane(contenu);
        getRootPane().setDefaultButton(sauver);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setSize(Math.max(385, getWidth()), getHeight());
        setMinimumSize(getSize());
        setLocationRelativeTo(parent);
    }
    private static JPanel champ(String nom, JComponent composant) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        JLabel label = Style.texte(nom, 13, true, Style.ENCRE);
        label.setLabelFor(composant);
        p.add(label, BorderLayout.NORTH);
        p.add(composant);
        return p;
    }
    private static JComboBox<String> horaires(String valeur) {
        JComboBox<String> combo = new JComboBox<>();
        for (int minutes = 0; minutes < 1440; minutes += 15)
            combo.addItem(LocalTime.of(minutes / 60, minutes % 60).toString());
        combo.setEditable(true);
        combo.setSelectedItem(valeur);
        return combo;
    }
    private void valider() {
        LocalTime h1, h2;
        try {
            h1 = LocalTime.parse(debut.getEditor().getItem().toString().strip(), HEURE);
            h2 = LocalTime.parse(fin.getEditor().getItem().toString().strip(), HEURE);
        } catch (DateTimeParseException e) { erreur.setText("Saisissez une heure entre 00:00 et 23:59."); return; }
        if (!h1.isBefore(h2)) { erreur.setText("L’heure de fin doit être après le début."); return; }
        String raison = motif.getText().strip();
        if (raison.isEmpty() || raison.length() > 250) {
            erreur.setText("Indiquez un motif de 1 à 250 caractères."); motif.requestFocusInWindow(); return;
        }
        Salle choix = (Salle) salle.getSelectedItem();
        if (choix == null) { erreur.setText("Aucune salle en service."); return; }
        String id = String.valueOf(choix.id()), jour = date.valeur().toString();
        resultat = existante == null
            ? new Request(Request.Action.AJOUTER, id, jour, h1.toString(), h2.toString(), raison)
            : new Request(Request.Action.MODIFIER, "" + existante.id(), id, jour, h1.toString(), h2.toString(), raison);
        dispose();
    }
    Request saisir() {
        setVisible(true);
        return resultat;
    }
}

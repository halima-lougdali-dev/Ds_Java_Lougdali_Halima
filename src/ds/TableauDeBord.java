package ds;

import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import ds.Modeles.*;

final class TableauDeBord extends JPanel {
    private final JLabel jour = Style.texte("", 14, false, new Color(204, 223, 239));
    private final JLabel salles = compteur(), total = compteur(), actives = compteur(), annulees = compteur();
    private final JLabel detailSalles = Style.texte("", 12, false, Style.SECONDAIRE);
    private final JLabel titreTotal = Style.texte("", 13, true, Style.ENCRE);
    private final DefaultTableModel planning = new DefaultTableModel(new String[]{"Date", "Horaire", "Salle", "Motif"}, 0) {
        @Override public boolean isCellEditable(int ligne, int colonne) { return false; }
    };
    private final CardLayout vues = new CardLayout();
    private final JPanel agenda = new JPanel(vues);
    private static final DateTimeFormatter JOUR_LONG = DateTimeFormatter.ofPattern("EEEE d MMMM uuuu", Locale.FRANCE);

    TableauDeBord(JButton ajouter, JButton consulter) {
        super(new BorderLayout(0, 14));
        setBackground(Style.FOND);
        setBorder(new EmptyBorder(14, 14, 14, 14));
        JPanel entete = new JPanel(new BorderLayout(12, 0));
        entete.setBackground(Style.ENCRE);
        entete.setBorder(new EmptyBorder(16, 20, 16, 20));
        JPanel titres = new JPanel(new GridLayout(0, 1, 0, 2));
        titres.setOpaque(false);
        titres.add(Style.texte("Planning des salles", 25, true, Color.WHITE));
        titres.add(jour);
        entete.add(titres);
        JPanel action = new JPanel(new GridBagLayout());
        action.setOpaque(false);
        action.add(ajouter);
        entete.add(action, BorderLayout.EAST);
        JPanel chiffres = new JPanel(new GridLayout(1, 4, 10, 0));
        chiffres.setOpaque(false);
        chiffres.add(carte(Style.texte("Salles en service", 13, true, Style.ENCRE), salles, detailSalles, Style.VERT));
        chiffres.add(carte(titreTotal, total, null, Style.BLEU));
        chiffres.add(carte(Style.texte("Actives", 13, true, Style.ENCRE), actives, null, Style.VERT));
        chiffres.add(carte(Style.texte("Annulées", 13, true, Style.ENCRE), annulees, null, Style.ROUGE));
        JPanel haut = new JPanel(new BorderLayout(0, 12));
        haut.setOpaque(false);
        haut.add(entete, BorderLayout.NORTH);
        haut.add(chiffres);
        add(haut, BorderLayout.NORTH);

        JPanel bloc = new JPanel(new BorderLayout(0, 10));
        bloc.setBackground(Color.WHITE);
        bloc.setBorder(Style.cadre(12, 16));
        JPanel ligne = new JPanel(new BorderLayout(10, 0));
        ligne.setOpaque(false);
        ligne.add(Style.texte("Prochaines réservations", 17, true, Style.ENCRE));
        ligne.add(consulter, BorderLayout.EAST);
        bloc.add(ligne, BorderLayout.NORTH);
        JTable table = new JTable(planning);
        Style.table(table);
        JScrollPane liste = new JScrollPane(table);
        liste.setBorder(BorderFactory.createEmptyBorder());
        agenda.add(liste, "liste");
        JLabel vide = Style.texte("Aucune réservation à venir.", 14, false, Style.SECONDAIRE);
        vide.setHorizontalAlignment(JLabel.CENTER);
        vide.setOpaque(true);
        vide.setBackground(Style.FOND);
        agenda.add(vide, "vide");
        bloc.add(agenda);
        add(bloc);
    }
    private static JLabel compteur() { return Style.texte("0", 28, true, Style.ENCRE); }
    private static JPanel carte(JLabel titre, JLabel valeur, JLabel precision, Color accent) {
        JPanel p = new JPanel(new BorderLayout(6, 4));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(3, 0, 0, 0, accent),
            Style.cadre(10, 12)));
        p.add(titre, BorderLayout.NORTH);
        JPanel nombres = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
        nombres.setOpaque(false);
        nombres.add(valeur);
        if (precision != null) { precision.setBorder(new EmptyBorder(9, 5, 0, 0)); nombres.add(precision); }
        p.add(nombres);
        return p;
    }
    void remplir(Salle[] catalogue, Reservation[] reservations, boolean admin) {
        LocalDateTime maintenant = LocalDateTime.now();
        jour.setText(maintenant.format(JOUR_LONG));
        long enService = Arrays.stream(catalogue).filter(Salle::disponible).count();
        long nbActives = Arrays.stream(reservations).filter(r -> r.statut().equals("ACTIVE")).count();
        salles.setText("" + enService);
        detailSalles.setText("/ " + catalogue.length);
        titreTotal.setText(admin ? "Réservations" : "Mes réservations");
        total.setText("" + reservations.length);
        actives.setText("" + nbActives);
        actives.getAccessibleContext().setAccessibleName("Réservations actives : " + nbActives);
        annulees.setText("" + (reservations.length - nbActives));
        planning.setRowCount(0);
        Arrays.stream(reservations).filter(r -> r.statut().equals("ACTIVE"))
            .filter(r -> !LocalDateTime.of(LocalDate.parse(r.date()), LocalTime.parse(r.debut())).isBefore(maintenant))
            .sorted(Comparator.comparing(Reservation::date).thenComparing(Reservation::debut).thenComparing(Reservation::salle))
            .limit(5).forEach(r -> planning.addRow(new Object[]{ChampDate.FORMAT.format(LocalDate.parse(r.date())),
                r.debut() + " – " + r.fin(), r.salle(), r.motif()}));
        vues.show(agenda, planning.getRowCount() == 0 ? "vide" : "liste");
    }
}

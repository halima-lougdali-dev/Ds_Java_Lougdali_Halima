package ds;

import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Le formulaire manipule un LocalDate. Seul le libellé utilise le format français. */
final class ChampDate extends JButton {
    static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.FRANCE);
    private static final DateTimeFormatter TITRE = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRANCE);
    private LocalDate valeur;
    private final LocalDate dateExistante;
    private final JPopupMenu popup = new JPopupMenu();

    ChampDate(LocalDate dateExistante) {
        this.dateExistante = dateExistante;
        choisir(dateExistante == null ? LocalDate.now() : dateExistante);
        Style.bouton(this, false);
        setHorizontalAlignment(LEFT);
        setToolTipText("Ouvrir le calendrier");
        addActionListener(e -> {
            dessiner(YearMonth.from(valeur));
            popup.show(this, 0, getHeight());
        });
    }
    LocalDate valeur() { return valeur; }

    private void choisir(LocalDate date) {
        valeur = date;
        setText(FORMAT.format(date) + "   ▾");
        getAccessibleContext().setAccessibleName("Choisir la date du " + FORMAT.format(date));
        popup.setVisible(false);
    }
    JPanel dessiner(YearMonth mois) {
        LocalDate aujourdhui = LocalDate.now();
        JPanel panneau = new JPanel(new BorderLayout(0, 7));
        panneau.setBackground(Color.WHITE);
        panneau.setBorder(new EmptyBorder(10, 10, 8, 10));
        JLabel titre = Style.texte(TITRE.format(mois), 15, true, Style.ENCRE);
        titre.setHorizontalAlignment(CENTER);
        JPanel navigation = new JPanel(new BorderLayout());
        navigation.setOpaque(false);
        navigation.add(fleche("‹", "Mois précédent", mois.minusMonths(1)), BorderLayout.WEST);
        navigation.add(titre);
        navigation.add(fleche("›", "Mois suivant", mois.plusMonths(1)), BorderLayout.EAST);
        panneau.add(navigation, BorderLayout.NORTH);
        JPanel grille = new JPanel(new GridLayout(7, 7, 2, 2));
        grille.setOpaque(false);
        for (String jour : new String[]{"Lu","Ma","Me","Je","Ve","Sa","Di"}) {
            JLabel label = Style.texte(jour, 12, true, Style.SECONDAIRE);
            label.setHorizontalAlignment(CENTER);
            grille.add(label);
        }
        int decalage = mois.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < 42; i++) {
            int jour = i - decalage + 1;
            if (jour < 1 || jour > mois.lengthOfMonth()) { grille.add(new JLabel()); continue; }
            LocalDate date = mois.atDay(jour);
            JButton b = new JButton(String.valueOf(jour));
            Style.bouton(b, date.equals(valeur));
            b.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
            b.setPreferredSize(new Dimension(34, 28));
            b.setEnabled(!date.isBefore(aujourdhui) || date.equals(dateExistante));
            b.getAccessibleContext().setAccessibleName(FORMAT.format(date));
            b.addActionListener(e -> choisir(date));
            grille.add(b);
        }
        panneau.add(grille);
        JButton retour = new JButton("Aujourd’hui");
        Style.bouton(retour, false);
        retour.addActionListener(e -> choisir(LocalDate.now()));
        panneau.add(retour, BorderLayout.SOUTH);
        popup.removeAll();
        popup.add(panneau);
        popup.revalidate();
        popup.repaint();
        return panneau;
    }
    private JButton fleche(String texte, String nom, YearMonth destination) {
        JButton b = new JButton(texte);
        Style.bouton(b, false);
        b.setToolTipText(nom);
        b.getAccessibleContext().setAccessibleName(nom);
        b.addActionListener(e -> dessiner(destination));
        return b;
    }
}

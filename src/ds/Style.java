package ds;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.metal.MetalButtonUI;
import javax.swing.table.JTableHeader;

final class Style {
    static final Color FOND = new Color(244, 247, 250);
    static final Color ENCRE = new Color(26, 48, 71);
    static final Color SECONDAIRE = new Color(72, 94, 111);
    static final Color LIGNE = new Color(211, 222, 230);
    static final Color BLEU = new Color(28, 83, 135);
    static final Color VERT = new Color(13, 103, 89);
    static final Color ROUGE = new Color(153, 57, 58);

    static void installer() {
        UIManager.put("swing.boldMetal", false);
        UIManager.put("Panel.background", FOND);
        UIManager.put("Label.foreground", ENCRE);
        UIManager.put("TabbedPane.selected", Color.WHITE);
        UIManager.put("TabbedPane.background", FOND);
        UIManager.put("TabbedPane.contentAreaColor", Color.WHITE);
        UIManager.put("TabbedPane.tabInsets", new Insets(7, 14, 7, 14));
        UIManager.put("OptionPane.yesButtonText", "Oui");
        UIManager.put("OptionPane.noButtonText", "Non");
        UIManager.put("OptionPane.cancelButtonText", "Annuler");
    }
    static JLabel texte(String valeur, int taille, boolean gras, Color couleur) {
        JLabel l = new JLabel(valeur);
        l.setFont(l.getFont().deriveFont(gras ? Font.BOLD : Font.PLAIN, (float) taille));
        l.setForeground(couleur);
        return l;
    }
    static Border cadre(int vertical, int horizontal) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LIGNE),
            new EmptyBorder(vertical, horizontal, vertical, horizontal));
    }
    static void bouton(JButton b, boolean principal) {
        b.setUI(new MetalButtonUI());
        b.setOpaque(true);
        b.setBackground(principal ? BLEU : Color.WHITE);
        b.setForeground(principal ? Color.WHITE : ENCRE);
        b.setBorder(cadre(7, 12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }
    static void table(JTable t) {
        t.setRowHeight(32);
        t.setFillsViewportHeight(true);
        t.setShowVerticalLines(false);
        t.setGridColor(LIGNE);
        t.setBackground(Color.WHITE);
        t.setForeground(ENCRE);
        t.setSelectionBackground(new Color(215, 234, 249));
        t.setSelectionForeground(ENCRE);
        JTableHeader h = t.getTableHeader();
        h.setBackground(FOND);
        h.setForeground(ENCRE);
        h.setFont(h.getFont().deriveFont(Font.BOLD));
        h.setPreferredSize(new Dimension(0, 30));
    }
}

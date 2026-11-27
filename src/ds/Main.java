package ds;

import javax.swing.*;

public final class Main {
    public static void main(String[] args) {
        try {
            Config config = Config.charger();
            switch (args.length == 0 ? "client" : args[0]) {
                case "serveur" -> ReservationServer.demarrer(config);
                case "client" -> SwingUtilities.invokeLater(() -> {
                    Style.installer();
                    new Fenetre(config).setVisible(true);
                });
                case "init" -> {
                    DatabaseConnection base = new DatabaseConnection(config);
                    try (var c = base.ouvrir()) { base.initialiser(c); }
                    System.out.println("Base initialisée.");
                }
                case "tests" -> Validation.executer(config);
                default -> throw new IllegalArgumentException("Modes : serveur, client, init, tests.");
            }
        } catch (Exception e) {
            System.err.println("Échec : " + e.getMessage());
            System.exit(1);
        }
    }
}

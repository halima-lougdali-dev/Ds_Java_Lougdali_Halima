package ds;

import java.io.Serializable;

final class Modeles {
    private Modeles() {}
    record Utilisateur(int id, String nom, String email, String role) implements Serializable {
        boolean admin() { return "ADMIN".equals(role); }
    }
    record Salle(int id, String nom, String type, int capacite, boolean disponible) implements Serializable {
        @Override public String toString() { return nom + " (" + capacite + " places)"; }
    }
    record Reservation(int id, int idUtilisateur, String utilisateur, int idSalle, String salle,
                       String date, String debut, String fin, String motif, String statut) implements Serializable {
        static String[] colonnes() {
            return new String[]{"N°", "Utilisateur", "Salle", "Date", "Début", "Fin", "Motif", "Statut"};
        }
        String[] ligne() {
            return new String[]{String.valueOf(id), utilisateur, salle, date, debut, fin, motif, statut};
        }
    }
}

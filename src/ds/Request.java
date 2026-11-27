package ds;

import java.io.Serializable;

public record Request(Action action, String... arguments) implements Serializable {
    public enum Action {
        CONNEXION, CONSULTER, AJOUTER, MODIFIER, ANNULER, SUPPRIMER,
        AJOUTER_SALLE, MODIFIER_SALLE, SUPPRIMER_SALLE, EXPORTER_CSV, SAUVEGARDER, RELIRE
    }
    public Request {
        if (action == null || arguments == null || arguments.length > 6) {
            throw new IllegalArgumentException("Requête incorrecte.");
        }
        for (String valeur : arguments) {
            if (valeur == null || valeur.length() > 512) throw new IllegalArgumentException("Argument incorrect.");
        }
    }
}

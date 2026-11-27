package ds;

import java.io.Serializable;
import ds.Modeles.*;

public record Response(boolean succes, String message, Utilisateur utilisateur,
                       Salle[] salles, Reservation[] reservations) implements Serializable {
    static Response ok(String message) { return new Response(true, message, null, null, null); }
    static Response erreur(String message) { return new Response(false, message, null, null, null); }
}

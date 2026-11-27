package ds;

import java.io.*;

/** Les trois flux n'acceptent que les types correspondant à leur usage. */
final class Flux {
    static void filtrer(ObjectInputStream in, String classes) {
        in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
            "maxdepth=12;maxarray=100000;" + classes + ";java.lang.String;!*"));
    }
    static void envoyer(ObjectOutputStream out, Serializable objet) throws IOException {
        out.writeObject(objet);
        out.reset();
        out.flush();
    }
}

package ds;

import java.io.*;
import java.net.*;

public final class ReservationClient implements Closeable {
    private final Socket socket = new Socket();
    private final ObjectOutputStream sortie;
    private final ObjectInputStream entree;

    public ReservationClient(String hote, int port) throws IOException {
        try {
            socket.connect(new InetSocketAddress(hote, port), 4000);
            socket.setSoTimeout(12000);
            sortie = new ObjectOutputStream(socket.getOutputStream());
            sortie.flush();
            entree = new ObjectInputStream(socket.getInputStream());
            Flux.filtrer(entree, "ds.Response;ds.Modeles$Utilisateur;ds.Modeles$Salle;ds.Modeles$Reservation");
        } catch (IOException e) { socket.close(); throw e; }
    }
    public synchronized Response envoyer(Request requete) throws IOException {
        try {
            Flux.envoyer(sortie, requete);
            if (entree.readObject() instanceof Response rep) return rep;
            throw new IOException("Réponse inattendue.");
        } catch (ClassNotFoundException e) { throw new IOException("Réponse inconnue.", e); }
    }
    @Override public void close() throws IOException { socket.close(); }
}

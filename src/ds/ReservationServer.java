package ds;

import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class ReservationServer implements AutoCloseable {
    public static void main(String[] args) {
        try {
            demarrer(Config.charger());
        } catch (Exception e) {
            System.err.println("Échec du serveur : " + e.getMessage());
            System.exit(1);
        }
    }

    static void demarrer(Config config) throws Exception {
        try (ReservationServer serveur = new ReservationServer(config)) {
            System.out.println("Serveur prêt sur " + config.lire("server.host") + ":" + serveur.port());
            serveur.servir();
        }
    }

    private final ServerSocket ecoute;
    private final Connection maintien;
    private final DatabaseConnection base;
    private final Fichiers fichiers;
    private final Set<Socket> clients = ConcurrentHashMap.newKeySet();

    ReservationServer(Config config) throws Exception {
        base = new DatabaseConnection(config);
        fichiers = new Fichiers(config.dossier);
        ecoute = new ServerSocket();
        try {
            ecoute.bind(new InetSocketAddress(config.lire("server.host"), config.port()));
            maintien = base.ouvrir();
            try { base.initialiser(maintien); }
            catch (Exception e) { maintien.close(); throw e; }
        } catch (Exception e) { ecoute.close(); throw e; }
    }
    int port() { return ecoute.getLocalPort(); }
    void servir() throws IOException {
        while (!ecoute.isClosed()) {
            Socket socket;
            try { socket = ecoute.accept(); }
            catch (SocketException e) { if (ecoute.isClosed()) return; throw e; }
            clients.add(socket);
            if (ecoute.isClosed()) { clients.remove(socket); socket.close(); return; }
            Thread thread = new Thread(() -> {
                try { new ClientHandler(socket, base, fichiers).run(); }
                finally { clients.remove(socket); }
            }, "client-" + socket.getPort());
            thread.start();
        }
    }
    @Override public void close() throws IOException, SQLException {
        ecoute.close();
        for (Socket client : clients) client.close();
        maintien.close();
    }
}

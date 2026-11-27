package ds;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.util.*;
import ds.Modeles.*;

final class Fichiers {
    private final Path dossier;
    Fichiers(Path dossier) { this.dossier = dossier; }

    synchronized void journaliser(String utilisateur, String operation, Response rep) {
        String ligne = String.join("\t", OffsetDateTime.now().toString(), champLog(utilisateur), operation,
            rep.succes() ? "OK" : "REFUS", champLog(rep.message()));
        try {
            Files.writeString(dossier.resolve("logs.txt"), ligne + System.lineSeparator(),
                StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { System.err.println("Écriture de logs.txt impossible : " + e.getMessage()); }
    }
    private static String champLog(String valeur) { return valeur.replaceAll("[\\p{Cntrl}]", " "); }

    Path chemin(Utilisateur u, String extension) {
        return dossier.resolve("exports").resolve("reservations-" + u.id() + "." + extension);
    }
    Path ecrire(Utilisateur u, Reservation[] liste, boolean csv) throws IOException {
        Path cible = chemin(u, csv ? "csv" : "bin");
        Files.createDirectories(cible.getParent());
        Path tmp = Files.createTempFile(cible.getParent(), "reservation-", ".tmp");
        try {
            if (csv) {
                try (BufferedWriter out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                    ligneCsv(out, Reservation.colonnes());
                    for (Reservation r : liste) ligneCsv(out, r.ligne());
                }
            } else {
                try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(tmp))) {
                    out.writeObject(liste);
                }
            }
            try { Files.move(tmp, cible, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, cible, StandardCopyOption.REPLACE_EXISTING); }
            return cible;
        } finally { Files.deleteIfExists(tmp); }
    }
    private static void ligneCsv(BufferedWriter out, String[] champs) throws IOException {
        StringJoiner ligne = new StringJoiner(";");
        for (String s : champs) ligne.add("\"" + s.replace("\"", "\"\"") + "\"");
        out.write(ligne.toString());
        out.newLine();
    }
    Reservation[] relire(Utilisateur u) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(chemin(u, "bin")))) {
            Flux.filtrer(in, "ds.Modeles$Reservation");
            if (in.readObject() instanceof Reservation[] liste) return liste;
            throw new IOException("Format de sauvegarde incorrect.");
        }
    }
}

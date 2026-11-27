CREATE TABLE IF NOT EXISTS Utilisateur (
    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nom VARCHAR(100) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    motDePasse VARCHAR(220) NOT NULL,
    role VARCHAR(12) NOT NULL CHECK (role IN ('ADMIN','UTILISATEUR'))
);
CREATE TABLE IF NOT EXISTS Salle (
    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nom VARCHAR(100) NOT NULL UNIQUE,
    type VARCHAR(80) NOT NULL,
    capacite INTEGER NOT NULL CHECK (capacite > 0),
    disponible BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS Reservation (
    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    idUtilisateur INTEGER NOT NULL REFERENCES Utilisateur(id),
    idSalle INTEGER REFERENCES Salle(id),
    date DATE NOT NULL,
    heureDebut TIME(0) NOT NULL,
    heureFin TIME(0) NOT NULL,
    motif VARCHAR(250) NOT NULL,
    statut VARCHAR(12) NOT NULL CHECK (statut IN ('ACTIVE','ANNULEE')),
    CHECK (heureDebut < heureFin),
    CHECK (EXTRACT(SECOND FROM heureDebut)=0 AND EXTRACT(SECOND FROM heureFin)=0)
);
-- Ces instructions mettent aussi à jour les bases créées avec la première version.
ALTER TABLE Reservation ADD COLUMN IF NOT EXISTS nomSalleArchivee VARCHAR(100);
ALTER TABLE Reservation ALTER COLUMN idSalle DROP NOT NULL;
ALTER TABLE Reservation ADD CONSTRAINT IF NOT EXISTS ck_reservation_salle CHECK (
    (idSalle IS NOT NULL AND nomSalleArchivee IS NULL) OR
    (idSalle IS NULL AND nomSalleArchivee IS NOT NULL AND statut='ANNULEE')
);
-- Chaque minute d'une réservation active appartient à une seule réservation.
CREATE TABLE IF NOT EXISTS Occupation (
    idSalle INTEGER NOT NULL REFERENCES Salle(id),
    jour DATE NOT NULL,
    minuteJour INTEGER NOT NULL CHECK (minuteJour BETWEEN 0 AND 1439),
    idReservation INTEGER NOT NULL REFERENCES Reservation(id) ON DELETE CASCADE,
    PRIMARY KEY (idSalle, jour, minuteJour)
);
CREATE INDEX IF NOT EXISTS idx_occupation_reservation ON Occupation(idReservation);
CREATE TRIGGER IF NOT EXISTS reserver_minutes AFTER INSERT, UPDATE ON Reservation
    FOR EACH ROW CALL 'ds.OccupationTrigger';

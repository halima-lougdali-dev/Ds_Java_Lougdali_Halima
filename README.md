# DS Java II — Réservation de salles

L’application utilise Swing pour l’interface, des sockets TCP pour les échanges et JDBC pour accéder à la base H2 embarquée. Le dossier contient une base **ReservationDB** déjà initialisée avec trois comptes et trois salles. Le pilote H2 fait partie du JAR.

## 1. Lancer l’application sous Windows

1. Ouvrez le dossier `Projet_ds` dans VS Code ou dans l’Explorateur. Ouvrez un terminal PowerShell dans ce dossier. Vous y trouverez `ReservationServeur.jar`, `ReservationSalles.jar` et `application.properties`.
2. Vérifiez Java avec `java -version`. Il faut Java 17 ou une version supérieure.
3. Dans ce premier terminal, lancez le serveur et attendez le message **Serveur prêt sur 127.0.0.1:5000**.

   ```powershell
   java -jar ReservationServeur.jar
   ```

4. Ouvrez un deuxième terminal dans le même dossier et lancez le client. Une fenêtre de connexion s’ouvre.

   ```powershell
   java -jar ReservationSalles.jar client
   ```

5. Connectez-vous avec l’un des comptes ci-dessous. Pour avoir trois clients simultanés, exécutez la commande du client dans deux terminaux supplémentaires. Un seul serveur suffit. Pour terminer la démonstration, fermez les fenêtres Swing puis utilisez **Ctrl+C** dans le terminal du serveur.

| Rôle | E-mail | Mot de passe de démonstration |
| --- | --- | --- |
| Administrateur | admin@ds.local | Admin2026 |
| Utilisatrice | amina@ds.local | Amina2026 |
| Utilisateur | yassine@ds.local | Yassine2026 |

## 2. Faire la démonstration du DS

1. **Administration des salles.** Connectez-vous comme administrateur. Dans **Salles**, ajoutez une salle « Labo Java », de type « TP », d’une capacité de 24 places, en service. Sélectionnez sa ligne pour modifier sa capacité. Pour suspendre les nouvelles réservations, décochez **En service**. Pour retirer définitivement une salle, sélectionnez-la, cliquez sur **Supprimer la salle** et confirmez. Ses réservations actives sont annulées et l’historique conserve le nom de la salle.
2. **Réservation.** Avec Amina, cliquez sur **Actualiser**, puis sur **Nouvelle réservation** dans le tableau de bord. Choisissez « Labo Java », ouvrez le calendrier et sélectionnez un jour à partir d’aujourd’hui. La date s’affiche au format `JJ/MM/AAAA`. Choisissez les heures dans les listes ou tapez une heure à la minute près, ajoutez un motif et cliquez sur **Enregistrer**. La réservation apparaît dans **Mes réservations**, où vous pouvez la retrouver en recherchant le motif ou la date.
3. **Concurrence.** Avec Yassine, demandez la même salle le même jour de `09:30` à `10:30`. Le serveur répond « Salle indisponible sur ce créneau ». Un début à `10:00` est accepté si ce nouveau créneau est libre. Le mode `tests` ci-dessous réalise également deux envois simultanés.
4. **Modification et annulation.** Avec Amina, sélectionnez une ligne active et cliquez sur **Modifier** pour déplacer le créneau. **Annuler** conserve la ligne avec le statut `ANNULEE` et libère le créneau. **Supprimer** efface définitivement la ligne après confirmation. Un utilisateur gère ses propres réservations. L’administrateur peut gérer l’ensemble.
5. **Statistiques.** Le tableau de bord affiche les salles en service, le total des réservations, les actives et les annulées. Le planning affiche les cinq prochaines réservations actives par ordre chronologique. Le bilan de l’administrateur porte sur tous les utilisateurs. Après une opération faite depuis un autre client, cliquez sur **Actualiser**.
6. **Fichiers.** Depuis l’onglet des réservations, **Exporter CSV** écrit un CSV UTF-8 séparé par des points-virgules. **Sauvegarder** écrit un fichier binaire avec `ObjectOutputStream`. **Relire la sauvegarde** affiche les données sauvegardées dans un tableau indépendant. Les fichiers se trouvent sur le serveur, dans `exports/reservations-<id>.csv` et `exports/reservations-<id>.bin`. Chaque nouvelle écriture remplace le fichier du même compte. `logs.txt` consigne la date, l’utilisateur, l’opération et son résultat.
7. **Perte de connexion.** Gardez un client ouvert, arrêtez le serveur avec **Ctrl+C**, puis cliquez sur **Actualiser**. Le client signale la coupure et revient à la connexion. Relancez le serveur et reconnectez-vous. Si une coupure survient pendant une modification, consultez la liste après reconnexion pour vérifier si le serveur l’avait déjà enregistrée.

## 3. Comprendre le code

```text
Projet_ds/
├── src/ds/                  Code Java de l’application et des tests
├── ReservationServeur.jar   Serveur autonome avec pilote JDBC et schéma SQL
├── ReservationSalles.jar    Client Swing, mode serveur et tests
├── application.properties   Adresse, port, accès JDBC et comptes initiaux
├── database/
│   ├── ReservationDB.mv.db  Base H2 prête à utiliser
│   └── schema.sql           Tables, clés, contraintes et déclencheur
├── compiler.ps1             Recompilation sous Windows
├── LICENCE-H2.txt           Licence du pilote embarqué
└── README.md                Guide du projet
```

À l’exécution, le serveur écrit `logs.txt` à la racine et crée `exports/` lors d’un export ou d’une sauvegarde.

| Étape | Fichiers dans `src/ds/` | Mécanisme à repérer |
| --- | --- | --- |
| 1. Démarrage et paramètres | `Main.java`, `Config.java` | Choix du mode et lecture de `Properties`. |
| 2. Accès aux données | `DatabaseConnection.java`, `ReservationDAO.java`, `OccupationTrigger.java` | Connexion JDBC, paramètres SQL, parcours du `ResultSet`, transactions et contrainte de concurrence. |
| 3. Objets échangés | `Modeles.java`, `Request.java`, `Response.java`, `Flux.java` | Les objets de données sont des `record` Java sérialisables. Une requête transporte une action et ses paramètres. Une réponse transporte le résultat et les données nécessaires. |
| 4. Réseau et threads | `ReservationServer.java`, `ClientHandler.java`, `ReservationClient.java` | `ServerSocket.accept()`, un `Thread` et un `Runnable` par connexion. Le serveur conserve l’identité authentifiée dans le gestionnaire de cette connexion. |
| 5. Interface Swing | `Fenetre.java` | `JFrame`, `JTabbedPane`, `JTable`, écouteurs de boutons et recherche. Les échanges réseau s’exécutent dans `SwingWorker.doInBackground()`. La méthode `done()` actualise l’écran sur le thread Swing. |
| 6. Fichiers et validation | `Fichiers.java`, `Validation.java`, `ValidationSwing.java` | Journal synchronisé, flux texte et binaires, clients concurrents et vérifications Swing. |

**Exemple du bouton Ajouter.** Le formulaire construit une `Request` avec l’action `AJOUTER`. Le `SwingWorker` l’envoie par le `ReservationClient`. Le `ClientHandler` vérifie la session, puis le DAO verrouille la salle, contrôle sa disponibilité et insère la réservation dans une transaction. Le serveur journalise le résultat et renvoie une `Response`. En cas de succès, le client relit les données pour mettre à jour le tableau et les statistiques.

**Garantie en base.** Le DS demande de refuser deux réservations qui se chevauchent. Les horaires ont une précision d’une minute. Pour `09:00–10:00`, le déclencheur crée les occupations de `09:00` jusqu’à `09:59` dans la même transaction. La clé primaire de `Occupation` est la combinaison salle, jour et minute. Une seconde réservation qui inclut `09:30` rencontre donc un doublon et toute son insertion est annulée. Après modification, annulation ou suppression, les occupations sont mises à jour dans la même transaction. La clé protège aussi les écritures SQL directes sur `Reservation`.

**Repères dans les supports du cours.** Relisez le chapitre GUI autour de la diapositive 77 pour `JTable`, Threads autour de la 17 pour `Runnable`, Les Flux autour de la 10 pour la composition des flux, Sérialisation autour des diapositives 9 à 13 pour les flux d’objets, Programmation Socket autour des diapositives 21 à 25 pour `ServerSocket`, et JDBC autour des diapositives 8 à 13 puis 37 à 41 pour la connexion et le DAO.

## 4. Relancer les tests

Depuis le dossier du projet, exécutez la commande suivante.

```powershell
java -jar ReservationSalles.jar tests
```

Les tests démarrent leur propre serveur sur un port libre et créent une base temporaire. Le premier message donne le dossier où examiner le journal, le CSV et le fichier binaire du test. La base livrée reste disponible pour la démonstration.

La suite vérifie l’authentification, les droits, trois sessions TCP simultanées, le CRUD des salles et des réservations, la concurrence, les créneaux contigus et le retour à l’état antérieur après un conflit. Elle vérifie aussi le CSV, la relecture binaire après suppression de l’original et la perte de connexion. Avec un environnement graphique, un test supplémentaire exerce les composants Swing, le filtre de la JTable et le retour à la fenêtre de connexion après coupure. À la fin, le terminal affiche **Tous les tests ont réussi.**

## 5. Recompiler et configurer

Après modification d’un fichier Java ou de `database/schema.sql`, fermez le serveur et les clients puis recompilez avec un **JDK 17 ou supérieur**. Le script utilise le pilote H2 du JAR livré et reconstruit `ReservationSalles.jar`.

```powershell
powershell -ExecutionPolicy Bypass -File .\compiler.ps1
java -jar ReservationSalles.jar tests
```

Si vous partez des sources seules, le script accepte aussi un pilote H2 2.3.232 fourni séparément via `-Pilote "C:\chemin\h2-2.3.232.jar"`. Le projet embarque le moteur et le pilote de [H2 2.3.232](https://github.com/h2database/h2database/tree/version-2.3.232).

**Paramètres.** `server.host` et `server.port` configurent l’écoute et la destination du client sur ce poste. `db.url`, `db.user` et `db.password` ouvrent la base livrée. Les entrées `admin.*`, `user1.*` et `user2.*` servent à créer les comptes applicatifs lors de l’initialisation d’une nouvelle base. La base stocke leurs mots de passe sous forme d’empreintes PBKDF2 salées. Modifier les valeurs initiales dans le fichier ne modifie pas les comptes déjà enregistrés.

**Nouvelle base pour un exercice.** Arrêtez le serveur, donnez un nouveau nom au fichier dans `db.url` (par exemple `jdbc:h2:./database/ReservationEssai`), adaptez les identifiants souhaités, puis lancez `java -jar ReservationSalles.jar init`. La nouvelle base contient les tables, les trois comptes et les trois salles de départ. Remettez l’URL et les accès JDBC d’origine pour retrouver la base livrée.

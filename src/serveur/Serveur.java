import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Base64;

public class Serveur {

    private Indexeur indexeur;

    private static final String AIDE = String.join("\n",
        "Commandes disponibles :",
        "  RECHERCHER <mot>          - Rechercher un mot",
        "  RECHERCHER_MULTI <mots>   - Rechercher plusieurs mots",
        "  DOUBLONS                  - Detecter les doublons",
        "  RECUPERER <fichier>       - Telecharger un fichier",
        "  ANNOTER <fichier> <mots>  - Annoter un fichier",
        "  AJOUT_STOPWORD <mot>      - Ajouter un stop-word",
        "  SUPPR_STOPWORD <mot>      - Supprimer un stop-word",
        "  REINDEXER                 - Reindexer et sauvegarder",
        "  AIDE                      - Afficher cette aide",
        "  QUITTER                   - Se deconnecter");
    private int port;

    public Serveur(int port) {
        this.port = port;
        this.indexeur = new Indexeur();
    }

    public void demarrer() {
        System.out.println("=== SERVEUR INDEXEUR ===");

        // On essaie de charger un index existant
        if (!indexeur.chargerIndex("index.dat")) {
            // Sinon on indexe depuis zero
            indexeur.chargerStopWords(new File("test-data/stop-words.txt"));
            indexeur.indexerDossier(new File("test-data"));
            indexeur.sauvegarderIndex("index.dat");
        }

        System.out.println("Indexation terminee.\n");

        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("Serveur demarre sur le port " + port);
            System.out.println("En attente de connexions...\n");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Client connecte : "
                    + clientSocket.getInetAddress().getHostAddress());

                Thread thread = new Thread(() -> gererClient(clientSocket));
                thread.start();
            }

        } catch (IOException e) {
            System.out.println("Erreur serveur : " + e.getMessage());
        }
    }

    private void gererClient(Socket clientSocket) {
        try {
            BufferedReader entree = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream()));
            PrintWriter sortie = new PrintWriter(
                clientSocket.getOutputStream(), true);

            sortie.println("=== Bienvenue sur le serveur d'indexation ===");
            sortie.println(AIDE);
            sortie.println("FIN_MESSAGE");

            String commande;

            while ((commande = entree.readLine()) != null) {
                System.out.println("Commande recue : " + commande);
                String reponse = traiterCommande(commande);
                sortie.println(reponse);
                sortie.println("FIN_MESSAGE");

                if (commande.equalsIgnoreCase("QUITTER")) {
                    break;
                }
            }

            clientSocket.close();
            System.out.println("Client deconnecte.");

        } catch (IOException e) {
            System.out.println("Erreur client : " + e.getMessage());
        }
    }

    private String traiterCommande(String commande) {
        if (commande.trim().isEmpty()) {
            return "Commande vide. Tapez AIDE pour la liste des commandes.";
        }
        String[] parties = commande.trim().split("\\s+", 2);
        String action = parties[0].toUpperCase();

        switch (action) {
            case "RECHERCHER":
                if (parties.length < 2) {
                    return "Erreur : precisez un mot a rechercher.";
                }
                return indexeur.rechercherTexte(parties[1]);

            case "RECHERCHER_MULTI":
                if (parties.length < 2) {
                    return "Erreur : precisez les mots a rechercher.";
                }
                return indexeur.rechercherMultipleTexte(parties[1]);

            case "DOUBLONS":
                return indexeur.detecterDoublonsTexte(new File("test-data"));

            case "RECUPERER":
                if (parties.length < 2) {
                    return "Erreur : precisez le nom du fichier.";
                }
                return recupererFichier(parties[1]);

            case "ANNOTER":
                if (parties.length < 2) {
                    return "Erreur : format attendu -> ANNOTER fichier mot1 mot2 ...";
                }
                String[] args2 = parties[1].split("\\s+", 2);
                if (args2.length < 2) {
                    return "Erreur : precisez le fichier et les mots cles.";
                }
                return indexeur.annoterFichier(args2[0], args2[1]);

            case "AJOUT_STOPWORD":
                if (parties.length < 2) {
                    return "Erreur : precisez le mot a ajouter.";
                }
                return indexeur.ajouterStopWord(parties[1]);

            case "SUPPR_STOPWORD":
                if (parties.length < 2) {
                    return "Erreur : precisez le mot a supprimer.";
                }
                return indexeur.supprimerStopWord(parties[1]);

            case "REINDEXER":
                indexeur.vider();   // AMELIORATION : on repart d'un index vide
                indexeur.chargerStopWords(new File("test-data/stop-words.txt"));
                indexeur.indexerDossier(new File("test-data"));
                indexeur.sauvegarderIndex("index.dat");
                return "Reindexation terminee et index sauvegarde.";

            case "AIDE":
                return AIDE;

            case "QUITTER":
                return "Au revoir !";

            default:
                return "Commande inconnue : " + action;
        }
    }

    private String recupererFichier(String nomFichier) {
        File dossier = new File("test-data");
        File fichier = new File(dossier, nomFichier);

        // AMELIORATION SECURITE : on refuse les chemins qui sortent du dossier
        // (ex. "RECUPERER ../../motdepasse.txt" lisait n'importe quel fichier)
        try {
            String base = dossier.getCanonicalPath() + File.separator;
            if (!fichier.getCanonicalPath().startsWith(base)) {
                return "Erreur : acces refuse.";
            }
        } catch (IOException e) {
            return "Erreur : chemin invalide.";
        }

        if (!fichier.isFile()) {
            return "Erreur : fichier introuvable.";
        }

        try {
            FileInputStream fis = new FileInputStream(fichier);
            byte[] contenu = fis.readAllBytes();
            fis.close();

            // On encode le fichier en Base64 pour le transfert
            String encode = Base64.getEncoder().encodeToString(contenu);
            return "FICHIER:" + nomFichier + ":" + encode;

        } catch (IOException e) {
            return "Erreur de lecture : " + e.getMessage();
        }
    }

    public static void main(String[] args) {
        Serveur serveur = new Serveur(5000);
        serveur.demarrer();
    }
}
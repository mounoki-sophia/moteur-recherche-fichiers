import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Base64;
import java.util.Scanner;

public class Client {

    private String adresse;
    private int port;

    public Client(String adresse, int port) {
        this.adresse = adresse;
        this.port = port;
    }

    public void demarrer() {
        try {
            Socket socket = new Socket(adresse, port);
            System.out.println("Connecte au serveur " + adresse + ":" + port + "\n");

            BufferedReader entree = new BufferedReader(
                new InputStreamReader(socket.getInputStream()));
            PrintWriter sortie = new PrintWriter(
                socket.getOutputStream(), true);
            Scanner clavier = new Scanner(System.in);

            // Lire le message de bienvenue
            lireReponse(entree);

            // Boucle de commandes
            while (true) {
                System.out.print("\n> ");
                String commande = clavier.nextLine().trim();

                if (commande.isEmpty()) {
                    continue;
                }

                // Envoyer la commande au serveur
                sortie.println(commande);

                // Lire la reponse
                String reponse = lireReponse(entree);

                // Traiter le cas d'un fichier recu
                if (reponse.startsWith("FICHIER:")) {
                    traiterFichierRecu(reponse);
                }

                if (commande.equalsIgnoreCase("QUITTER")) {
                    break;
                }
            }

            socket.close();
            clavier.close();
            System.out.println("Deconnecte.");

        } catch (IOException e) {
            System.out.println("Impossible de se connecter au serveur : " + e.getMessage());
        }
    }

    private String lireReponse(BufferedReader entree) throws IOException {
        StringBuilder sb = new StringBuilder();
        String ligne;

        while ((ligne = entree.readLine()) != null) {
            if (ligne.equals("FIN_MESSAGE")) {
                break;
            }

            // Si c'est un fichier, on ne l'affiche pas directement
            if (ligne.startsWith("FICHIER:")) {
                sb.append(ligne);
                return sb.toString();
            }

            System.out.println(ligne);
            sb.append(ligne).append("\n");
        }

        return sb.toString();
    }

    private void traiterFichierRecu(String reponse) {
        // Format : FICHIER:nom:contenuBase64
        String[] parties = reponse.split(":", 3);

        if (parties.length < 3) {
            System.out.println("Erreur de reception du fichier.");
            return;
        }

        // AMELIORATION SECURITE : on ne garde que le nom du fichier
        // et on l'enregistre dans un dossier dedie
        String nomFichier = new java.io.File(parties[1]).getName();
        new java.io.File("telechargements").mkdirs();
        String contenuBase64 = parties[2];

        try {
            byte[] contenu = Base64.getDecoder().decode(contenuBase64);
            FileOutputStream fos = new FileOutputStream("telechargements/" + nomFichier);
            fos.write(contenu);
            fos.close();

            System.out.println("Fichier recu et sauvegarde : telechargements/" + nomFichier);
            System.out.println("Taille : " + contenu.length + " octets");

        } catch (IOException e) {
            System.out.println("Erreur sauvegarde : " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        // Par defaut on se connecte en local
        String adresse = "localhost";
        int port = 5000;

        // Mais on peut preciser une autre adresse
        if (args.length >= 1) {
            adresse = args[0];
        }
        if (args.length >= 2) {
            port = Integer.parseInt(args[1]);
        }

        Client client = new Client(adresse, port);
        client.demarrer();
    }
}
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

public class ExploreurFichiers {

    public static void main(String[] args) {

        File dossier = new File("test-data");

        if(!dossier.exists() || !dossier.isDirectory()) {
            System.out.println("Dossier invalide !");
            return;
        }

        File[] fichiers = dossier.listFiles();

        for(File fichier: fichiers) {
            System.out.println("===" + fichier.getName() + " ===");
            lireFichier(fichier);
            System.out.println();
        }
    }

    public static void lireFichier(File fichier) {
        try {
            BufferedReader lecteur = new BufferedReader(new FileReader(fichier));
            String ligne;

            while ((ligne = lecteur.readLine()) != null) {
                System.out.println(" " + ligne);
            }
            lecteur.close();

        } catch (IOException e) {
            System.out.println("Erreur de lecture : " + e.getMessage());
        }
    }

}
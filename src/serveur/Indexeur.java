import java.io.File;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.io.InputStream;
import java.io.InputStreamReader;
import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.Directory;
import com.drew.metadata.Tag;
import java.io.FileOutputStream;
import java.io.ObjectOutputStream;
import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.text.Normalizer;

public class Indexeur {

    // Nouvelle structure : mot -> (fichier -> nombre d'occurrences)
    private HashMap<String, HashMap<String, Integer>> index;
    private Set<String> stopWords;

    // Nombre total de mots par fichier (pour calculer TF)
    private HashMap<String, Integer> totalMotsParFichier;

    // Nombre total de fichiers indexes
    private int nombreFichiers;

    public Indexeur() {
        index = new HashMap<>();
        stopWords = new HashSet<>();
        totalMotsParFichier = new HashMap<>();
        nombreFichiers = 0;
    }

    // AMELIORATION : un seul endroit pour normaliser le texte.
    // Minuscules + suppression des accents, pour que "gâteau" et "gateau"
    // soient le meme mot a l'indexation ET a la recherche.
    public static String normaliser(String texte) {
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase().trim();
    }

    // Decoupe un texte en mots normalises
    private static String[] decouper(String texte) {
        return normaliser(texte).split("[^a-z0-9]+");
    }

    // AMELIORATION : vider l'index avant une reindexation,
    // sinon chaque REINDEXER doublait les occurrences.
    public synchronized void vider() {
        index.clear();
        totalMotsParFichier.clear();
        nombreFichiers = 0;
    }

    // Methode synchronisee pour ajouter un mot a l'index
    private synchronized void ajouterMotIndex(String mot, String nomFichier) {
        if (!index.containsKey(mot)) {
            index.put(mot, new HashMap<>());
        }

        HashMap<String, Integer> fichiers = index.get(mot);
        fichiers.put(nomFichier, fichiers.getOrDefault(nomFichier, 0) + 1);
    }

    private synchronized void setTotalMots(String nomFichier, int total) {
        totalMotsParFichier.put(nomFichier, total);
    }

    public void chargerStopWords(File fichier) {
        try {
            BufferedReader lecteur = new BufferedReader(new FileReader(fichier));
            String ligne;

            while ((ligne = lecteur.readLine()) != null) {
                ligne = normaliser(ligne);
                if (!ligne.isEmpty()) {
                    stopWords.add(ligne);
                }
            }

            lecteur.close();
            System.out.println("Stop-words charges : " + stopWords.size() + " mots");

        } catch (IOException e) {
            System.out.println("Pas de fichier stop-words, on continue sans.");
        }
    }

    public void indexerDossier(File dossier) {
        if (!dossier.exists() || !dossier.isDirectory()) {
            System.out.println("Dossier invalide !");
            return;
        }

        File[] fichiers = dossier.listFiles();
        List<Thread> threads = new ArrayList<>();

        for (File fichier : fichiers) {
            if (fichier.isFile()) { 
                if (fichier.getName().equals("stop-words.txt")) {
                    continue;
                }

                // Chaque fichier est indexe dans un thread separe
                Thread thread = new Thread(() -> {
                    if (fichier.getName().endsWith(".txt")) {
                        indexerFichier(fichier);
                    } else if (fichier.getName().endsWith(".pdf")) {
                        indexerPDF(fichier);
                    } else if (fichier.getName().endsWith(".jpg")
                            || fichier.getName().endsWith(".jpeg")
                            || fichier.getName().endsWith(".png")) {
                        indexerImage(fichier);
                    }
                });

                threads.add(thread);
                thread.start();
            }
        }

        // On attend que tous les threads aient termine
        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                System.out.println("Thread interrompu : " + e.getMessage());
            }
        }

        // On compte le nombre de fichiers indexes
        nombreFichiers = totalMotsParFichier.size();
    }

    private void indexerFichier(File fichier) {
        try {
            BufferedReader lecteur = new BufferedReader(new FileReader(fichier));
            String ligne;
            int totalMots = 0;

            while ((ligne = lecteur.readLine()) != null) {
                String[] mots = decouper(ligne);

                for (String mot : mots) {
                    if (mot.length() <= 2) {
                        continue;
                    }

                    if (stopWords.contains(mot)) {
                        continue;
                    }

                    totalMots++;
                    ajouterMotIndex(mot, fichier.getName());
                }
            }

            lecteur.close();
            setTotalMots(fichier.getName(), totalMots);
            System.out.println("Indexe : " + fichier.getName() + " (" + totalMots + " mots)");

        } catch (IOException e) {
            System.out.println("Erreur : " + e.getMessage());
        }
    }
    
    private void indexerPDF(File fichier) {
        try {
            ProcessBuilder pb = new ProcessBuilder("pdftotext", fichier.getPath(), "-");
            Process processus = pb.start();

            BufferedReader lecteur = new BufferedReader(
                new InputStreamReader(processus.getInputStream()));

            String ligne;
            int totalMots = 0;

            while ((ligne = lecteur.readLine()) != null) {
                String[] mots = decouper(ligne);

                for (String mot : mots) {
                    if (mot.length() <= 2) {
                        continue;
                    }

                    if (stopWords.contains(mot)) {
                        continue;
                    }

                    totalMots++;
                    ajouterMotIndex(mot, fichier.getName());
                }
            }

            lecteur.close();
            processus.waitFor();

            setTotalMots(fichier.getName(), totalMots);
            System.out.println("Indexe (PDF) : " + fichier.getName() + " (" + totalMots + " mots)");

        } catch (IOException | InterruptedException e) {
            System.out.println("Erreur PDF : " + e.getMessage());
        }
    }

    private void indexerImage(File fichier) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(fichier);
            int totalMots = 0;

            for (Directory directory : metadata.getDirectories()) {
                for (Tag tag : directory.getTags()) {
                    String contenu = tag.getTagName() + " " + tag.getDescription();
                    String[] mots = decouper(contenu);

                    for (String mot : mots) {
                        if (mot.length() <= 2) {
                            continue;
                        }

                        if (stopWords.contains(mot)) {
                            continue;
                        }

                        totalMots++;
                        ajouterMotIndex(mot, fichier.getName());
                    }
                }
            }

            setTotalMots(fichier.getName(), totalMots);
            System.out.println("Indexe (IMAGE) : " + fichier.getName()
                + " (" + totalMots + " mots EXIF)");

        } catch (Exception e) {
            System.out.println("Erreur EXIF : " + e.getMessage());
        }
    }
    
    private double calculerTF(String mot, String fichier) {
        // TF = occurrences du mot / total de mots dans le fichier
        HashMap<String, Integer> fichiers = index.get(mot);
        if (fichiers == null || !fichiers.containsKey(fichier)) {
            return 0;
        }
        int occurrences = fichiers.get(fichier);
        int totalMots = totalMotsParFichier.get(fichier);
        return (double) occurrences / totalMots;
    }

    private double calculerIDF(String mot) {
        // IDF = log(nombre total de fichiers / nombre de fichiers contenant le mot)
        HashMap<String, Integer> fichiers = index.get(mot);
        if (fichiers == null) {
            return 0;
        }
        return Math.log((double) nombreFichiers / fichiers.size());
    }

    public synchronized void rechercher(String motCle) {
        motCle = normaliser(motCle);

        System.out.println("\nRecherche : \"" + motCle + "\"");

        if (!index.containsKey(motCle)) {
            System.out.println("Aucun resultat.");
            return;
        }

        HashMap<String, Integer> fichiers = index.get(motCle);
        double idf = calculerIDF(motCle);

        System.out.println("Trouve dans " + fichiers.size() + " fichier(s) :");

        for (String fichier : fichiers.keySet()) {
            double tf = calculerTF(motCle, fichier);
            double tfidf = tf * idf;
            int occurrences = fichiers.get(fichier);

            System.out.println("  - " + fichier
                + " (occurrences: " + occurrences
                + ", TF: " + String.format("%.4f", tf)
                + ", IDF: " + String.format("%.4f", idf)
                + ", TF-IDF: " + String.format("%.4f", tfidf) + ")");
        }
    }

    public synchronized void rechercherMultiple(String requete) {
        String[] mots = decouper(requete);

        System.out.println("\nRecherche multiple : \"" + requete + "\"");

        // On calcule le score total par fichier
        HashMap<String, Double> scores = new HashMap<>();

        for (String mot : mots) {
            if (!index.containsKey(mot)) {
                continue;
            }

            HashMap<String, Integer> fichiers = index.get(mot);
            double idf = calculerIDF(mot);

            for (String fichier : fichiers.keySet()) {
                double tf = calculerTF(mot, fichier);
                double tfidf = tf * idf;

                scores.put(fichier,
                    scores.getOrDefault(fichier, 0.0) + tfidf);
            }
        }

        if (scores.isEmpty()) {
            System.out.println("Aucun resultat.");
            return;
        }

        // On trie les resultats par score decroissant
        scores.entrySet().stream()
            .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
            .forEach(entree -> {
                System.out.println("  - " + entree.getKey()
                    + " (score: " + String.format("%.4f", entree.getValue()) + ")");
            });
    }

    public void afficherIndex() {
        System.out.println("\n=== INDEX (" + index.size() + " mots) ===");
        for (Map.Entry<String, HashMap<String, Integer>> entree : index.entrySet()) {
            System.out.println(entree.getKey() + " -> " + entree.getValue());
        }
    }

    public void detecterDoublons(File dossier) {
        System.out.println("\n=== DETECTION DE DOUBLONS ===");

        // Hash -> liste des fichiers ayant ce hash
        HashMap<String, Set<String>> empreintes = new HashMap<>();

        File[] fichiers = dossier.listFiles();

        for (File fichier : fichiers) {
            if (!fichier.isFile()) {
                continue;
            }

            String hash = calculerHash(fichier);
            if (hash == null) {
                continue;
            }

            if (!empreintes.containsKey(hash)) {
                empreintes.put(hash, new HashSet<>());
            }
            empreintes.get(hash).add(fichier.getName());
        }

        // On affiche les groupes de doublons
        boolean doublonsTrouves = false;

        for (Map.Entry<String, Set<String>> entree : empreintes.entrySet()) {
            if (entree.getValue().size() > 1) {
                doublonsTrouves = true;
                System.out.println("Doublons trouves :");
                for (String nom : entree.getValue()) {
                    System.out.println("  - " + nom);
                }
            }
        }

        if (!doublonsTrouves) {
            System.out.println("Aucun doublon detecte.");
        }
    }

    // AMELIORATION : l'empreinte est calculee sur les octets du fichier
    // (et non ligne par ligne), ce qui fonctionne aussi pour les PDF et les images.
    private String calculerHash(File fichier) {
        try (FileInputStream fis = new FileInputStream(fichier)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] tampon = new byte[8192];
            int lus;
            while ((lus = fis.read(tampon)) != -1) {
                md.update(tampon, 0, lus);
            }

            // On convertit le hash en texte hexadecimal
            byte[] hashBytes = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }

            return sb.toString();

        } catch (IOException | NoSuchAlgorithmException e) {
            System.out.println("Erreur hash : " + e.getMessage());
            return null;
        }
    }

    // AMELIORATION : resultats tries par pertinence (TF-IDF decroissant)
    public synchronized String rechercherTexte(String motCle) {
        final String mot = normaliser(motCle);
        StringBuilder sb = new StringBuilder();

        if (!index.containsKey(mot)) {
            return "Aucun resultat pour \"" + mot + "\".";
        }

        HashMap<String, Integer> fichiers = index.get(mot);
        double idf = calculerIDF(mot);

        sb.append("Resultats pour \"" + mot + "\" :\n");

        List<String> noms = new ArrayList<>(fichiers.keySet());
        noms.sort((f1, f2) -> Double.compare(calculerTF(mot, f2), calculerTF(mot, f1)));

        for (String fichier : noms) {
            double tf = calculerTF(mot, fichier);
            double tfidf = tf * idf;
            int occurrences = fichiers.get(fichier);

            sb.append("  - " + fichier
                + " (occurrences: " + occurrences
                + ", TF-IDF: " + String.format("%.4f", tfidf) + ")\n");
        }

        return sb.toString();
    }

    public void sauvegarderIndex(String chemin) {
        try {
            ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(chemin));
            oos.writeObject(index);
            oos.writeObject(totalMotsParFichier);
            oos.writeInt(nombreFichiers);
            oos.writeObject(stopWords);
            oos.close();
            System.out.println("Index sauvegarde dans " + chemin);
        } catch (IOException e) {
            System.out.println("Erreur sauvegarde : " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public boolean chargerIndex(String chemin) {
        File fichier = new File(chemin);
        if (!fichier.exists()) {
            return false;
        }

        try {
            ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(chemin));
            index = (HashMap<String, HashMap<String, Integer>>) ois.readObject();
            totalMotsParFichier = (HashMap<String, Integer>) ois.readObject();
            nombreFichiers = ois.readInt();
            stopWords = (Set<String>) ois.readObject();
            ois.close();
            System.out.println("Index charge depuis " + chemin);
            return true;
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Erreur chargement : " + e.getMessage());
            return false;
        }
    }

    public synchronized String annoterFichier(String nomFichier, String motsCles) {
        // AMELIORATION : on refuse d'annoter un fichier qui n'est pas indexe
        if (!totalMotsParFichier.containsKey(nomFichier)) {
            return "Erreur : le fichier \"" + nomFichier + "\" n'est pas indexe.";
        }
        String[] mots = decouper(motsCles);
        int ajouts = 0;

        for (String mot : mots) {
            if (mot.length() <= 2) {
                continue;
            }

            if (!index.containsKey(mot)) {
                index.put(mot, new HashMap<>());
            }

            HashMap<String, Integer> fichiers = index.get(mot);
            fichiers.put(nomFichier, fichiers.getOrDefault(nomFichier, 0) + 1);
            ajouts++;
        }

        // Mettre a jour le total de mots
        totalMotsParFichier.put(nomFichier,
            totalMotsParFichier.getOrDefault(nomFichier, 0) + ajouts);

        return "Annotation ajoutee : " + ajouts + " mot(s) associe(s) a " + nomFichier;
    }

    public synchronized String ajouterStopWord(String mot) {
        mot = normaliser(mot);
        stopWords.add(mot);
        return "Stop-word ajoute : \"" + mot + "\" (total : " + stopWords.size() + ")"
            + "\nIl sera ignore a la prochaine commande REINDEXER.";
    }

    public synchronized String supprimerStopWord(String mot) {
        mot = normaliser(mot);
        if (stopWords.remove(mot)) {
            return "Stop-word supprime : \"" + mot + "\" (total : " + stopWords.size() + ")";
        }
        return "Stop-word introuvable : \"" + mot + "\"";
    }

    public synchronized String rechercherMultipleTexte(String requete) {
        String[] mots = decouper(requete);
        StringBuilder sb = new StringBuilder();

        HashMap<String, Double> scores = new HashMap<>();

        for (String mot : mots) {
            if (!index.containsKey(mot)) {
                continue;
            }

            HashMap<String, Integer> fichiers = index.get(mot);
            double idf = calculerIDF(mot);

            for (String fichier : fichiers.keySet()) {
                double tf = calculerTF(mot, fichier);
                double tfidf = tf * idf;
                scores.put(fichier,
                    scores.getOrDefault(fichier, 0.0) + tfidf);
            }
        }

        if (scores.isEmpty()) {
            return "Aucun resultat pour \"" + requete + "\".";
        }

        sb.append("Resultats pour \"" + requete + "\" :\n");

        scores.entrySet().stream()
            .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
            .forEach(entree -> {
                sb.append("  - " + entree.getKey()
                    + " (score: " + String.format("%.4f", entree.getValue()) + ")\n");
            });

        return sb.toString();
    }

    public String detecterDoublonsTexte(File dossier) {
        StringBuilder sb = new StringBuilder();
        HashMap<String, Set<String>> empreintes = new HashMap<>();

        File[] fichiers = dossier.listFiles();

        for (File fichier : fichiers) {
            if (!fichier.isFile()) {
                continue;
            }

            String hash = calculerHash(fichier);
            if (hash == null) {
                continue;
            }

            if (!empreintes.containsKey(hash)) {
                empreintes.put(hash, new HashSet<>());
            }
            empreintes.get(hash).add(fichier.getName());
        }

        boolean doublonsTrouves = false;

        for (Map.Entry<String, Set<String>> entree : empreintes.entrySet()) {
            if (entree.getValue().size() > 1) {
                doublonsTrouves = true;
                sb.append("Doublons trouves :\n");
                for (String nom : entree.getValue()) {
                    sb.append("  - " + nom + "\n");
                }
            }
        }

        if (!doublonsTrouves) {
            sb.append("Aucun doublon detecte.");
        }

        return sb.toString();
    }

    public static void main(String[] args) {
        Indexeur indexeur = new Indexeur();
        indexeur.chargerStopWords(new File("test-data/stop-words.txt"));
        indexeur.indexerDossier(new File("test-data"));

        indexeur.rechercherMultiple("gateau chocolat");

        indexeur.detecterDoublons(new File("test-data"));
    }
}
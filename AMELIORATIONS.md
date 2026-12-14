# Améliorations de l'indexeur de fichiers

Chaque modification est marquée par un commentaire `AMELIORATION` dans le code.

## Corrections de bugs
- **REINDEXER doublait l'index** : les occurrences s'ajoutaient à l'ancien index. L'index est maintenant vidé avant chaque réindexation (`Indexeur.vider()`).
- **Doublons sur les PDF et les images** : l'empreinte SHA-256 était calculée ligne par ligne, ce qui ne marche pas avec un fichier binaire. Elle est maintenant calculée sur les octets du fichier.
- **Accents** : « gâteau » et « gateau » étaient deux mots différents. Le texte est normalisé (minuscules, accents retirés) au même endroit pour l'indexation et la recherche (`normaliser()`, `decouper()`).

## Sécurité
- **RECUPERER** : `RECUPERER ../../fichier` permettait de lire n'importe quel fichier du serveur. Les chemins qui sortent de `test-data` sont maintenant refusés.
- **Client** : le fichier reçu est enregistré dans `telechargements/`, en ne gardant que son nom.

## Fiabilité avec plusieurs clients
- Les méthodes qui lisent ou modifient l'index (`rechercherTexte`, `rechercherMultipleTexte`, `annoterFichier`, `ajouterStopWord`, `supprimerStopWord`) sont `synchronized`, pour que deux clients ne modifient pas l'index en même temps.

## Confort d'utilisation
- Les résultats de `RECHERCHER` sont triés par pertinence (TF-IDF décroissant).
- Nouvelle commande `AIDE`, et message clair pour une commande vide.
- `ANNOTER` refuse un fichier qui n'est pas indexé.
- `AJOUT_STOPWORD` précise que le mot sera ignoré à la prochaine réindexation.

## Données de test
- `Domicile.pdf` (justificatif de domicile avec des données personnelles) et `document.pdf` ont été retirés.
- Les coordonnées GPS de `photo.jpg` ont été supprimées. Les autres métadonnées (marque, modèle, date) restent, pour tester l'indexation EXIF.

## Lancer le projet
```
javac -cp "lib/*" -d out src/serveur/*.java src/client/*.java
java -cp "out:lib/*" Serveur          # dans un premier terminal
java -cp out Client                   # dans un second terminal
```
Sous Windows, remplacer `:` par `;` dans le classpath.

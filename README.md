# Moteur de recherche de fichiers

Projet de Licence 2 Informatique-Électronique (module Info4B), 2025-2026.

Un **serveur Java** parcourt un dossier, indexe les mots de chaque fichier (texte, PDF et métadonnées des photos) et répond aux recherches de **plusieurs clients connectés en même temps**. Les résultats sont classés par pertinence avec le score **TF-IDF**.

![Session du client](captures/terminal.jpg)

## Fonctionnalités
- Architecture client-serveur avec des sockets, un thread par client
- Indexation en parallèle (un thread par fichier) et sauvegarde de l'index sur disque
- Recherche d'un mot ou de plusieurs mots, classée par pertinence (TF-IDF)
- Mots vides ignorés (stop-words), annotations de fichiers
- Détection des doublons par empreinte SHA-256
- Récupération d'un fichier depuis le serveur (encodé en Base64)

## Commandes du client
`RECHERCHER` · `RECHERCHER_MULTI` · `DOUBLONS` · `RECUPERER` · `ANNOTER` · `AJOUT_STOPWORD` · `SUPPR_STOPWORD` · `REINDEXER` · `AIDE` · `QUITTER`

## Lancer le projet
```
javac -cp "lib/*" -d out src/serveur/*.java src/client/*.java
java -cp "out:lib/*" Serveur      # premier terminal
java -cp out Client               # second terminal
```
Sous Windows, remplacer `:` par `;`. L'indexation des PDF utilise l'outil `pdftotext`.

Les améliorations apportées après le rendu (sécurité, accents, réindexation) sont détaillées dans [AMELIORATIONS.md](AMELIORATIONS.md).

**Technologies :** Java, sockets TCP, threads, TF-IDF, metadata-extractor

## Droits

© 2026 Sophia Mounoki. Tous droits réservés.
Ce code est publié pour présenter mon travail. Il ne peut pas être copié ni réutilisé sans mon accord.

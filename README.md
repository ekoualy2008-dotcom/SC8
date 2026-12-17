# SC8 0.3 — Le plaisir de lire, sans limites.

## Générer l'APK avec GitHub (gratuit, sans rien installer)
1. Créez un compte sur github.com puis un dépôt (bouton "New").
2. Décompressez SC8.zip et envoyez son contenu ("Add file > Upload files") ; le dossier `app`
   et les fichiers `build.gradle` et `settings.gradle` doivent être à la racine du dépôt.
3. Le dossier caché `.github` est souvent oublié à l'envoi : s'il manque, faites "Add file > Create new file",
   nommez-le `.github/workflows/apk.yml` et collez le contenu du fichier du même nom.
4. Onglet "Actions" > "APK" > ouvrez l'exécution, puis téléchargez "SC8-apk".
   En cas d'échec (croix rouge), copiez le message d'erreur et envoyez-le moi.

## Ou avec Android Studio
Ouvrez le dossier, puis Build > Build APK(s).

## Installer
Décompressez le fichier téléchargé, ouvrez `app-debug.apk` sur le téléphone et autorisez
l'installation depuis cette source. Android 8 ou plus récent.
SC8 utilise un nouvel identifiant (com.sc8.app) : si vous aviez installé « LECTURE », c'est une autre application.

## Utilisation
Importer, toucher pour lire, appui long pour favoris / catégorie / suppression.
Texte (EPUB, TXT, RTF, DOCX) : bouton Menu = chapitres (avec leurs vrais titres pour les EPUB), marque-pages,
recherche dans le chapitre ou dans tout le livre (sans tenir compte des accents ni des majuscules),
taille, police, marges, interligne.
Pages (PDF, CBZ, images) : balayer ou toucher les bords pour tourner, pincer ou toucher deux fois pour zoomer,
Menu = aller à la page, marque-pages, sens de lecture (manga droite → gauche).

## Tests (Java 17+)
    javac -d /tmp/t app/src/main/java/com/sc8/app/core/*.java tests/CoreTest.java && java -cp /tmp/t CoreTest

## Pas encore fait
MOBI, DOC, CBR (formats qui demandent une bibliothèque de décodage supplémentaire) ; vraies couvertures
(les couvertures sont générées) ; détection automatique des fichiers ; collections ; lecture verticale et
double page ; dictionnaire et traduction ; animations dans les lecteurs.

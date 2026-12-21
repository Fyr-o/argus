# Dash cam sur ancien téléphone

Appli Android qui transforme un vieux téléphone en dash cam : enregistrement en boucle,
protection des clips après un choc ou un appui sur un bouton, arrêt en cas de surchauffe.

Cible de départ : Samsung Galaxy J5 2016 (Android 6.0.1 ou 7.1.1). Version minimale : Android 6 (API 23).

## Ce que fait la version 0.1

- Filme en segments de 1 à 3 minutes avec la caméra arrière, en 1080p par défaut.
- Continue écran noir ou appli en arrière-plan (service au premier plan avec notification).
- Efface les segments les plus anciens quand l'espace réservé est plein (6 Go par défaut),
  et garde toujours 500 Mo libres.
- Protège le segment précédent, le segment en cours et le suivant :
  - après un choc détecté par l'accéléromètre (seuil réglable, 2 g par défaut) ;
  - après un appui sur PROTÉGER, sur un bouton de volume ou sur « Protéger » dans la notification.
- Range les clips protégés à part, jamais effacés par la boucle.
- Écrit sur la carte microSD si elle est présente.
- Coupe l'enregistrement si la batterie dépasse 55 °C, ou si elle tombe sous 10 % téléphone débranché.
- Son coupé par défaut.
- Incruste la date, l'heure, la vitesse et la position GPS dans la vidéo (en haut à droite),
  et écrit une trace GPS (`.gpx`) à côté de chaque segment. Si le téléphone ne supporte pas
  l'incrustation, il filme sans.
- Démarre tout seul quand le téléphone est branché (ou au redémarrage s'il est branché),
  et s'arrête 3 minutes après le débranchement (réglable). Le démarrage au branchement
  marche sur Android 6 et 7 (le J5) ; Android 8 et plus le bloquent quand l'appli est fermée.

- Bouton CLIPS : liste des clips protégés et de la boucle, avec miniature et durée.
  Toucher un clip le lit ; boutons Protéger / Libérer, Partager, Carte (ouvre la position
  du début du clip) et Supprimer.

- Passe en 720p au segment suivant si la batterie atteint 45 °C, et revient en 1080p sous 40 °C.
- Au premier lancement, un écran guide : autorisations, fixation du téléphone, branchement.

- Compteur de trajets : distance du trajet en cours à l'écran, et un carnet (Clips › Trajets)
  avec date, durée, distance, vitesse moyenne et maximale de chaque trajet de plus de 200 m.

- Copie par Wi-Fi (Clips › Copier par Wi-Fi) : le téléphone affiche une adresse à ouvrir dans le
  navigateur de l'ordinateur, sur le même Wi-Fi, pour télécharger les clips et leurs traces GPS.
  Le partage ne tourne que tant que cet écran est ouvert, et l'adresse contient une clé au hasard.

## Où sont les vidéos

`Android/data/io.github.fyro.dashcam/files/Movies/` (sur la carte SD ou la mémoire interne) :

- `boucle/` : la boucle, effacée au fur et à mesure ;
- `proteges/` : les clips protégés.

Branche le téléphone en USB sur un ordinateur pour les copier.

## Installer l'APK

1. Onglet **Actions** du dépôt, dernière exécution réussie de « Build APK », artefact `dashcam-debug-apk`.
2. Copier l'APK sur le téléphone et l'ouvrir. Android demande d'autoriser les sources inconnues.

## Fixer le téléphone

L'appli est verrouillée en paysage, haut du téléphone à gauche (rotation dans le sens inverse
des aiguilles d'une montre depuis la position portrait). Caméra arrière vers la route.

## Compiler soi-même

Android Studio, ou en ligne de commande avec un SDK Android installé :

```
./gradlew testDebugUnitTest assembleDebug
```

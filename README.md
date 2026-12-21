# Argus

**La dash cam qui redonne vie à un vieux téléphone.**

Argus, c'est le géant aux cent yeux de la mythologie grecque, celui qui ne dormait jamais.
Ici, c'est une appli Android qui transforme un vieux smartphone en caméra embarquée. Le téléphone reste
fixé au pare-brise et branché sur l'allume-cigare. Il filme la route à chaque trajet, sans
qu'on y touche, et garde les vidéos utiles en cas d'incident.

Elle est pensée pour du matériel ancien : testée pour un Samsung Galaxy J5 de 2016, elle
fonctionne à partir d'Android 6.

## Ce qu'elle fait

| Fonction | En bref |
|---|---|
| Enregistrement en boucle | Segments de 1 à 3 minutes. Quand l'espace réservé est plein, le plus ancien est effacé. |
| Protection des clips | Un choc détecté par l'accéléromètre, ou un appui sur PROTÉGER (ou un bouton de volume), met de côté le segment d'avant, celui en cours et le suivant. |
| Incrustation | Date, heure, vitesse et position GPS écrites dans la vidéo, avec une trace GPS (`.gpx`) à côté de chaque segment. |
| Démarrage automatique | L'enregistrement démarre quand on branche le téléphone et s'arrête quelques minutes après le débranchement. |
| Chaleur et batterie | Passage en 720p vers 45 °C, arrêt à 55 °C, arrêt propre si la batterie se vide téléphone débranché. |
| Écran noir | Filme écran éteint pour moins chauffer et ne pas distraire. |
| Clips | Relire, partager, protéger ou libérer, voir sur une carte, supprimer. |
| Trajets | Distance, durée, vitesse moyenne et maximale de chaque trajet. |
| Copie par Wi-Fi | Télécharger les clips depuis le navigateur d'un ordinateur du même Wi-Fi, sans câble. |

Les vidéos restent sur le téléphone : rien n'est envoyé sur Internet.

## Comment ça marche

### Un trajet, du branchement au débranchement

```mermaid
flowchart LR
    A([Contact mis<br/>téléphone branché]) --> B[Démarrage<br/>automatique]
    B --> C[Enregistrement<br/>en boucle]
    C -->|choc ou PROTÉGER| D[Clips protégés]
    C -->|segment terminé| E[(Boucle)]
    E -->|espace plein| F[Le plus ancien<br/>est effacé]
    C --> G([Contact coupé<br/>téléphone débranché])
    G -->|après 3 min| H[Arrêt propre<br/>trajet enregistré]
```

### La boucle et la protection

Chaque segment dure une à trois minutes. Un choc protège trois segments : celui d'avant,
celui en cours et le suivant, pour avoir ce qui s'est passé avant et après.

```mermaid
flowchart LR
    S1[Segment 1] --> S2[Segment 2] --> S3["Segment 3<br/>💥 choc"] --> S4[Segment 4] --> S5[Segment 5]
    S2 -. protégé .-> P[(Clips protégés<br/>jamais effacés)]
    S3 -. protégé .-> P
    S4 -. protégé .-> P
    S1 -. boucle pleine .-> X[Effacé]
```

### Garder le téléphone en bon état

```mermaid
flowchart TD
    T{Température<br/>de la batterie} -->|moins de 40 °C| N[1080p]
    T -->|45 °C et plus| R[720p au segment suivant]
    R -->|redescend sous 40 °C| N
    T -->|55 °C et plus| S[Arrêt et alerte]
    B{Batterie,<br/>téléphone débranché} -->|10 % ou moins| S2[Arrêt propre]
```

### Où sont rangés les fichiers

```mermaid
flowchart TD
    M["Android/data/io.github.fyro.argus/files/Movies<br/>(carte microSD si présente)"] --> L[boucle/]
    M --> P[proteges/]
    L --> L1["DC_20261221_120742.mp4<br/>DC_20261221_120742.gpx"]
    P --> P1["DC_20261221_114502.mp4<br/>DC_20261221_114502.gpx"]
```

### Organisation du code

```mermaid
flowchart TD
    subgraph ecrans [Écrans]
        MA[MainActivity<br/>aperçu, PROTÉGER, écran noir]
        ON[OnboardingActivity<br/>premier lancement]
        GA[GalleryActivity<br/>clips]
        TA[TripsActivity<br/>trajets]
        WA[WifiShareActivity<br/>copie Wi-Fi]
        SA[SettingsActivity<br/>réglages]
    end
    subgraph service [Service au premier plan]
        RS[RecordingService<br/>caméra, segments]
        VO[VideoOverlay<br/>incrustation]
        LT[LocationTracker<br/>GPS]
        SD[ShockDetector<br/>accéléromètre]
        TG[ThermalGovernor<br/>chaleur]
    end
    AS[AutoStartReceiver<br/>branchement, redémarrage] --> RS
    MA <-->|aperçu, état| RS
    RS --> VO
    RS --> LT
    RS --> SD
    RS --> TG
    RS --> LS[LoopStorage<br/>boucle, protection]
    RS --> GW[GpxWriter<br/>traces GPS]
    RS --> TL[TripLog<br/>carnet de trajets]
    GA --> LS
    WA --> SS[ShareServer<br/>serveur web local]
    SS --> LS
```

## Installer

1. Télécharger l'APK : onglet **Actions**, dernière exécution réussie de « Build APK », artefact
   `argus-debug-apk`.
2. Le copier sur le téléphone et l'ouvrir. Android demande d'autoriser l'installation
   d'applis de sources inconnues.
3. Au premier lancement, un écran guide les trois étapes : autoriser la caméra et la position,
   fixer le téléphone, le brancher.

## Installer le téléphone dans la voiture

- En paysage, le haut du téléphone à gauche, la caméra arrière vers la route.
- Derrière le rétroviseur, sans réduire le champ de vision du conducteur.
- Coque retirée pour mieux évacuer la chaleur.
- Chargeur allume-cigare d'au moins 2 A.
- Ne pas laisser le téléphone au pare-brise voiture garée en plein soleil.

## Bon à savoir

- Le démarrage au branchement marche appli fermée sur Android 6 et 7. Android 8 et plus
  bloquent ce démarrage quand l'appli est fermée.
- Si un téléphone ne supporte pas l'incrustation, l'appli filme quand même, sans le texte.
- La copie Wi-Fi ne tourne que tant que son écran est ouvert, et l'adresse contient une clé
  tirée au hasard à chaque fois.
- Filmer la route pour son usage personnel est toléré en France. La diffusion des images
  est encadrée : floutez visages et plaques avant de publier une vidéo.

## Développer

Kotlin, CameraX 1.4, Android 6 minimum (API 23).

```
./gradlew testDebugUnitTest assembleDebug
```

Chaque pull request est compilée par GitHub Actions, avec les tests unitaires et un test de
bout en bout sur un téléphone virtuel Android 7.1 (caméra émulée, faux trajet GPS). Les
captures de ce test sont publiées sur la branche `resultats-tests`.

## Licence

[MIT](LICENSE) : libre de réutiliser, modifier et redistribuer le code, en gardant la mention
de licence. Fourni sans garantie : une vidéo de l'appli n'a pas de valeur de preuve assurée.

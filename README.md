<p align="center">
  <img src="docs/images/banniere.svg" alt="Argus, la dash cam qui redonne vie à un vieux téléphone" width="100%">
</p>

<p align="center">
  <a href="https://github.com/Fyr-o/argus/actions/workflows/build.yml"><img src="https://github.com/Fyr-o/argus/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <a href="https://github.com/Fyr-o/argus/actions/workflows/emulator.yml"><img src="https://github.com/Fyr-o/argus/actions/workflows/emulator.yml/badge.svg" alt="Test sur téléphone virtuel"></a>
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 6.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licence-MIT-blue" alt="Licence MIT"></a>
</p>

<p align="center">
  <a href="#-aperçu">Aperçu</a> ·
  <a href="#-fonctionnalités">Fonctionnalités</a> ·
  <a href="#-installation">Installation</a> ·
  <a href="#-compatibilité">Compatibilité</a> ·
  <a href="#-comment-ça-marche">Comment ça marche</a> ·
  <a href="#-développer">Développer</a>
</p>

---

Un vieux smartphone dort dans un tiroir ? **Argus** le transforme en caméra embarquée. Fixé au
pare-brise et branché sur l'allume-cigare, il filme la route à chaque trajet, sans qu'on y
touche, et met de côté les vidéos utiles en cas d'incident.

- **Gratuit, sans publicité, sans compte.** Les vidéos restent sur le téléphone : rien n'est envoyé sur Internet.
- **Pensé pour le vieux matériel.** Testé pour un Samsung Galaxy J5 de 2016, fonctionne dès Android 6.
- **Zéro manipulation en route.** Démarrage au branchement, arrêt au débranchement, protection automatique sur choc.

> *Argus, c'est le géant aux cent yeux de la mythologie grecque, celui qui ne dormait jamais.*

## 📸 Aperçu

<table>
  <tr>
    <td width="50%"><img src="docs/images/enregistrement.jpg" alt="Écran d'enregistrement"><br><sub><b>En route.</b> Aperçu caméra, gros bouton PROTÉGER, mode écran noir.</sub></td>
    <td width="50%"><img src="docs/images/video.jpg" alt="Image extraite d'une vidéo"><br><sub><b>Dans la vidéo.</b> Date, heure, vitesse et position GPS incrustées.</sub></td>
  </tr>
  <tr>
    <td><img src="docs/images/clips.jpg" alt="Liste des clips"><br><sub><b>Clips.</b> Relire, partager, protéger, voir sur une carte.</sub></td>
    <td><img src="docs/images/wifi.jpg" alt="Copie par Wi-Fi"><br><sub><b>Copie par Wi-Fi.</b> Récupérer les vidéos depuis un ordinateur, sans câble.</sub></td>
  </tr>
  <tr>
    <td colspan="2" align="center"><img src="docs/images/accueil.jpg" alt="Premier lancement" width="50%"><br><sub><b>Premier lancement.</b> Trois étapes guidées, une seule fois.</sub></td>
  </tr>
</table>

<sub>Captures prises automatiquement sur un téléphone virtuel Android 7.1 avec une caméra simulée (d'où le damier).</sub>

## ✨ Fonctionnalités

| | Fonction | En bref |
|---|---|---|
| 🔁 | **Enregistrement en boucle** | Segments de 1 à 3 minutes. Quand l'espace réservé est plein, le plus ancien est effacé. |
| 💥 | **Protection sur choc** | Un choc détecté par l'accéléromètre, un appui sur PROTÉGER ou sur un bouton de volume met de côté le segment d'avant, celui en cours et le suivant. |
| 🛰️ | **GPS incrusté** | Date, heure, vitesse et position écrites dans la vidéo, plus une trace `.gpx` à côté de chaque segment. |
| 🔌 | **Démarrage automatique** | Démarre au branchement, s'arrête proprement quelques minutes après le débranchement. |
| 🌡️ | **Chaleur et batterie** | Passe en 720p vers 45 °C, s'arrête à 55 °C, s'arrête proprement si la batterie se vide. |
| 🌑 | **Écran noir** | Filme écran éteint pour moins chauffer et ne pas distraire. |
| 🎞️ | **Clips** | Relire, partager, protéger ou libérer, voir sur une carte, supprimer. |
| 🧭 | **Trajets** | Distance, durée, vitesses moyenne et maximale de chaque trajet. |
| 🖥️ | **Envoi vers le PC** | Les clips protégés partent tout seuls dans un dossier partagé Windows dès que le téléphone capte le Wi-Fi de la maison. [Mode d'emploi](docs/envoi-pc.md) |
| 📶 | **Copie par Wi-Fi** | Télécharger les clips depuis le navigateur d'un ordinateur du même Wi-Fi. |
| 🛟 | **Relance automatique** | Si la caméra plante ou si Android ferme l'appli en route, l'enregistrement repart tout seul. Un journal de bord garde la trace de chaque incident. |
| 💾 | **Carte microSD** | Les vidéos vont sur la carte si elle est présente. |

## 📥 Installation

1. **Télécharger l'APK** : page [Releases](https://github.com/Fyr-o/argus/releases/latest),
   fichier `Argus-x.y.z.apk`, directement depuis le téléphone.
2. **L'installer** : ouvrir le fichier. Android demande d'autoriser l'installation depuis
   cette source. Les mises à jour s'installent par-dessus, sans perdre vidéos ni réglages.
3. **Suivre le premier lancement** : autoriser la caméra et la position, fixer le téléphone, le brancher.

### Dans la voiture

- En paysage, le haut du téléphone à gauche, la caméra arrière vers la route.
- Derrière le rétroviseur, sans réduire le champ de vision du conducteur.
- Coque retirée pour mieux évacuer la chaleur, chargeur allume-cigare d'au moins 2 A.
- Ne pas laisser le téléphone au pare-brise voiture garée en plein soleil.
- Sur un Samsung récent, activer « Protéger la batterie » pour limiter la charge à 85 %.

## 📱 Compatibilité

| Android | Enregistrement, choc, GPS, clips | Démarrage au branchement |
|---|---|---|
| 6 et 7 | ✅ | ✅ même appli fermée |
| 8 et plus | ✅ | ✅ après avoir autorisé « Afficher par-dessus les autres applis » (proposé au premier lancement) |

Sans cette autorisation, une notification « Téléphone branché, touche pour filmer » s'affiche
au branchement. L'arrêt automatique au débranchement fonctionne sur toutes les versions. Si un téléphone ne
supporte pas l'incrustation, Argus filme quand même, sans le texte.

## ⚙️ Comment ça marche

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

<details>
<summary><b>Organisation du code</b></summary>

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

</details>

## ❓ Bon à savoir

- **Vie privée.** Le son est enregistré par défaut ; il se coupe dans les Réglages. Pensez à prévenir vos passagers.
- **Copie Wi-Fi.** Elle ne tourne que tant que son écran est ouvert, et l'adresse contient une clé tirée au hasard à chaque fois.
- **Droit.** Filmer la route pour son usage personnel est toléré en France. La diffusion des
  images est encadrée : floutez visages et plaques avant de publier une vidéo.

## 🛠️ Développer

Kotlin 2.2, CameraX 1.4, Android 6 minimum (API 23), cible Android 16 (API 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Chaque pull request passe par GitHub Actions :

- **Build APK** : tests unitaires et compilation de l'APK.
- **Test sur téléphone virtuel** : installation sur un émulateur Android 7.1 avec caméra simulée et
  faux trajet GPS, enregistrement, protection, puis captures d'écran et images des vidéos publiées sur la
  branche `resultats-tests`.

Les contributions sont les bienvenues : ouvrez une issue pour un bug ou une idée, ou une pull request.

## 📄 Licence

Distribué sous licence [MIT](LICENSE) : libre de réutiliser, modifier et redistribuer le code, en
gardant la mention de licence. Fourni sans garantie : une vidéo de l'appli n'a pas de valeur de
preuve assurée.

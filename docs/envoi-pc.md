# Envoyer les clips protégés sur le PC

Argus peut déposer tout seul les clips protégés (et leur trace GPS) dans un dossier
partagé de ton PC Windows, dès que le téléphone capte le Wi-Fi de la maison.
Rien à installer sur le PC.

## 1. Sur le PC : partager un dossier (une fois)

1. Crée un dossier, par exemple `C:\Argus`.
2. Clic droit sur le dossier > **Propriétés** > onglet **Partage** > **Partage avancé…**
3. Coche **Partager ce dossier**. Le nom du partage est `Argus`.
4. **Autorisations** > sélectionne ton compte (ou **Tout le monde**) > coche **Modifier** > **OK**.
5. Note le nom du PC : **Paramètres > Système > Informations système**, ligne « Nom de l'appareil ».

Le réseau Wi-Fi de la maison doit être en **Réseau privé** sur le PC
(Paramètres > Réseau et Internet > Wi-Fi > ton réseau), sinon Windows bloque le partage.

## 2. Dans Argus : Réglages > Envoi vers le PC

| Réglage | Exemple |
|---|---|
| Dossier partagé | `\\NOM-DU-PC\Argus` ou `\\192.168.1.20\Argus` |
| Utilisateur | le nom du compte Windows, ou l'adresse e-mail d'un compte Microsoft |
| Mot de passe | le mot de passe de ce compte (pas le code PIN) |

Touche **Tester et envoyer maintenant** : Argus dit tout de suite si ça marche.

## Ça ne marche pas ?

- **« PC introuvable »** : le PC est éteint, en veille profonde, ou sur un autre réseau. Essaie
  avec l'adresse IP du PC (commande `ipconfig` dans un terminal, ligne « Adresse IPv4 »).
- **« Identifiant ou mot de passe refusé »** : avec un compte Microsoft, utilise l'adresse
  e-mail et le mot de passe du compte, pas le code PIN. Si tu te connectes sans mot de passe
  (Windows Hello), crée un compte local dédié à Argus et donne-lui l'accès au dossier.
- **« Accès refusé »** : l'autorisation **Modifier** manque sur le partage ou sur le dossier.

## Bon à savoir

- Les envois ne partent qu'en Wi-Fi, jamais en 4G.
- Un clip déjà envoyé n'est pas renvoyé, même si tu le supprimes du PC.
- Un envoi coupé en route laisse un fichier `.part` sur le PC, remplacé au prochain essai.

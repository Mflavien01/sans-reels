# Installer Sans Réels

- [Sur Android](#sur-android) : un fichier à télécharger, quelques minutes.
- [Sur iPhone](#sur-iphone-en-test) : en test, il faut un Mac.

C'est gratuit, sans compte à créer et sans publicité.

## Sur Android

Il faut **Android 11 ou plus** (Paramètres → À propos du téléphone).

### 1. Télécharger et installer

1. Sur le téléphone, ouvrir ce lien : **[télécharger sans-reels.apk](https://github.com/Mflavien01/sans-reels/releases/latest/download/sans-reels.apk)**.
2. Ouvrir le fichier téléchargé. Si Android le demande, autoriser le navigateur (ou l'app Fichiers) à installer des applis inconnues.
3. Play Protect peut afficher un avertissement, car l'app ne vient pas du Play Store. Le code est public : chacun peut le lire, ou compiler l'app soi-même.

### 2. Activer le blocage

1. Ouvrir **Sans Réels** et toucher **Ouvrir les réglages**.
2. Choisir Sans Réels dans la liste (sur Samsung : « Applications installées ») et l'activer.

**Android répond « Accès refusé » ou « Paramètre restreint » ?** C'est normal pour une app installée hors du Play Store :

1. Paramètres → Applications → **Sans Réels**.
2. Toucher **⋮** en haut à droite, puis **Autoriser les paramètres restreints**.
3. Revenir dans Sans Réels et recommencer.

Le menu ⋮ peut n'apparaître qu'après un premier refus.

### 3. Choisir ce qui est bloqué

Un interrupteur par blocage : réels Instagram, fil « Pour vous », Explorer, Shorts YouTube, TikTok, navigateur. Le temps de réels par jour se règle juste en dessous.

Essayer quelques jours comme ça avant de verrouiller.

### 4. Faire poser le code

Passer le téléphone à un proche : cette personne choisit un code d'au moins 6 chiffres, sans le montrer, et le note de son côté. Les choix sont alors figés, et l'app ne peut plus être coupée ni désinstallée sans le code.

Code perdu : l'app peut s'ouvrir sans lui après 24 h d'attente.

### Mettre à jour

Les mises à jour ne sont pas automatiques. Si un code est posé : entrer le code, puis **Retirer le code**. Télécharger ensuite le nouveau fichier avec le même lien et l'installer par-dessus. Les réglages sont gardés.

## Sur iPhone (en test)

Apple interdit à une app d'en modifier une autre. Sur iPhone, Sans Réels ouvre donc les **sites** d'Instagram, de YouTube et de TikTok, sans ce qui défile sans fin.

Elle n'est pas sur l'App Store. Il faut :

- un iPhone sous **iOS 17 ou plus** et son câble ;
- un **Mac** avec [Xcode](https://apps.apple.com/app/xcode/id497799835) (gratuit, plusieurs Go) ;
- un compte Apple, gratuit. **Avec un compte gratuit, l'app s'arrête au bout de 7 jours** : il faut rebrancher l'iPhone et refaire l'étape 3. Le programme développeur d'Apple, payant, évite cette corvée.

### 1. Préparer le Mac

1. Ouvrir Xcode une fois, accepter la licence et installer le composant **iOS** s'il est proposé.
2. [Télécharger le code](https://github.com/Mflavien01/sans-reels/archive/refs/heads/main.zip), le décompresser et ouvrir `ios/SansReels.xcodeproj`.
3. À gauche, cliquer sur **SansReels** (icône bleue), puis sur **SansReels** sous « Targets », puis sur **Signing & Capabilities**.
4. Dans **Team**, choisir son compte Apple (**Add Account…** s'il n'y est pas).
5. Dans **Bundle Identifier**, remplacer `app.sansreels.ios` par un nom à soi, par exemple `app.sansreels.ios.prenom`.

### 2. Préparer l'iPhone

1. Le brancher au Mac, le déverrouiller et accepter **« Se fier à cet ordinateur »**.
2. Activer **Réglages → Confidentialité et sécurité → Mode développeur**, tout en bas. L'iPhone redémarre. Si ce réglage n'apparaît pas, laisser l'iPhone branché avec Xcode ouvert, puis rouvrir Réglages.

### 3. Installer

1. En haut de Xcode, choisir l'iPhone dans la liste, puis appuyer sur **▶**.
2. Si l'iPhone refuse d'ouvrir l'app : **Réglages → Général → VPN et gestion de l'appareil**, toucher le compte, puis **Faire confiance**. Relancer ensuite.
3. Se connecter à Instagram, YouTube ou TikTok dans Sans Réels, et choisir les blocages dans la roue dentée.

### 4. Bloquer les vraies apps

Tant que la vraie app Instagram est là, rien n'empêche de l'ouvrir. Une fois que tout marche dans Sans Réels :

1. Supprimer les vraies apps Instagram, TikTok et YouTube. Les brouillons gardés dedans sont perdus, et leurs notifications s'arrêtent.
2. Dans **Réglages → Temps d'écran**, interdire l'installation et la suppression d'apps.
3. Faire verrouiller ces réglages par un proche, avec son code et son compte Apple.

Ne pas utiliser les **limites de temps** : elles bloquent aussi le site, donc Instagram dans Sans Réels. Safari reste un contournement possible.

Il faudra peut-être lever ces restrictions pour réinstaller Sans Réels.

## Un problème ?

Ouvrir une [issue](https://github.com/Mflavien01/sans-reels/issues) avec le modèle du téléphone, sa version d'Android ou d'iOS et ce qui se passe. Ne pas y mettre de capture montrant des messages ou des noms.

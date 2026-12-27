# Sans Réels

App Android gratuite pour garder Instagram sans les réels et TikTok sans « Pour toi », et arrêter de scroller. Elle
fonctionne par-dessus les apps officielles : rien à modifier, pas de root, et **aucune permission, pas même Internet**.

*Free Android app (UI in French) that blocks Reels in the official Instagram app (with an optional daily
allowance), hides the "For you" feed, keeps the "Following" feed open, and can be locked with a code chosen by someone you trust. No root, no
Internet permission.*

![Le fil masqué dans un faux Instagram de test, l'écran verrouillé et les réglages](docs/apercu.png)

## Ce qu'elle fait

| Où | Ce qui change |
| --- | --- |
| Réels | 15 min par jour, réglable : aucun, 5, 15, 30 ou 60 min. Ensuite, ils se referment dès l'ouverture |
| Icône Réels | Cachée quand il ne reste plus de temps, et l'emplacement ne réagit plus |
| Fil « Pour vous » | Masqué ; un bouton ouvre le fil des comptes suivis |
| Fil des suivis | Toujours ouvert, sans limite |
| Réel reçu en message | Se regarde seul, sans passer au suivant ; non décompté |
| Page Explorer | Grille masquée, la recherche reste |
| Stories, messages, profils | Inchangés |
| TikTok | S'ouvre sur les messages. « Pour toi » et Explorer masqués ; suivis, messages, profils et recherche restent ouverts |
| YouTube et navigateurs courants | Shorts, pages Réels et fil TikTok refermés |

Chaque blocage a son interrupteur, à régler avant de poser le code : on peut par exemple garder YouTube libre et ne bloquer qu'Instagram. Le navigateur suit les mêmes choix.

Les vidéos publiées par les comptes suivis restent visibles dans le fil des suivis.

## Installer

- **Android 11 ou plus** : [télécharger l'APK](https://github.com/Mflavien01/sans-reels/releases/latest/download/sans-reels.apk) et l'ouvrir.
- **iPhone (en test)** : il faut un Mac et Xcode.

**[Guide pas à pas pour Android et iPhone](INSTALLER.md)**, avec la solution si Android répond « Accès refusé ».

## Le code

Un proche le choisit (6 chiffres ou plus). Tant qu'il est posé, on ne peut ni changer les réglages, ni couper ou
désinstaller l'app.

- 5 essais, puis 5 minutes d'attente, doublées à chaque erreur.
- Sans le code, l'app s'ouvre après 24 h d'attente. Redémarrer relance l'attente.
- Pour mettre à jour ou désinstaller l'app : entrer le code, puis « Retirer le code ».

L'app aide à tenir une décision, ce n'est pas un coffre-fort : le mode sans échec, adb, une réinitialisation du
téléphone ou un navigateur peu courant permettent de la contourner.

## Vie privée

Un service d'accessibilité peut lire ce qui s'affiche. Celui-ci ne s'en sert que pour repérer les réels, les fils, les
adresses à bloquer et les réglages qui permettraient de le couper. Rien n'est enregistré, à part le code (haché), les
réglages et le temps passé. Rien ne peut être envoyé : l'app n'a pas accès à Internet, ce que chacun peut vérifier dans
[AndroidManifest.xml](app/src/main/AndroidManifest.xml).

## Limites

- Une mise à jour d'Instagram peut casser le blocage (voir plus bas).
- Repères relevés sur Instagram 459, en décembre 2026. Ceux de YouTube n'ont pas été vérifiés sur la vraie app.
- TikTok n'a été essayé que sur une imitation, pas encore sur la vraie app. L'app doit être en français ou en anglais.
- Une vidéo TikTok ouverte depuis un profil, un message ou la recherche peut laisser passer aux suivantes.
- En quittant Instagram, un cache peut rester à l'écran environ une demi-seconde.
- Le son d'une vidéo masquée peut parfois s'entendre.
- Les autres icônes d'Instagram ne se resserrent pas : il reste un vide à la place des Réels.

## iPhone

Une version iPhone est en test dans [`ios/`](ios/README.md). iOS interdit de modifier l'app Instagram : elle ouvre les sites d'Instagram, de YouTube et de TikTok, sans les réels, les Shorts ni « Pour toi ». [Comment l'installer](INSTALLER.md#sur-iphone-en-test).

## Compiler

Avec un JDK 21 et le SDK Android 36 :

    ./gradlew :app:testDebugUnitTest :app:assembleRelease

L'APK est dans `app/build/outputs/apk/release/`. Il est signé avec la clé de debug de la machine : une version
compilée ailleurs ne peut pas remplacer celle des Releases sans désinstallation.

## Réparer après une mise à jour d'Instagram

L'app reconnaît les écrans grâce aux identifiants de vues utilisés dans
[ReelsBlockerService.kt](app/src/main/kotlin/app/sansreels/ReelsBlockerService.kt). Pour lire les nouveaux, téléphone
branché en USB :

    adb shell uiautomator dump /sdcard/ig.xml && adb pull /sdcard/ig.xml

Ce fichier contient le texte affiché à l'écran : ne pas le publier tel quel dans une issue.

`:fauxinsta` contient un faux Instagram, un faux YouTube et un faux TikTok (mêmes noms de paquet, mêmes identifiants) pour essayer l'app sur
un émulateur. Ne pas l'installer sur un vrai téléphone.

## Licence

[MIT](LICENSE). Projet indépendant, sans lien avec Instagram, Meta, YouTube ou TikTok.

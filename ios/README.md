# Sans Réels pour iPhone (en test)

iOS n'autorise aucune app à modifier l'affichage d'une autre. Cette version ouvre donc les **sites** d'Instagram, de YouTube et de TikTok dans sa propre fenêtre et en retire ce qui se fait défiler sans fin.

> Essayée avec un vrai compte Instagram dans le simulateur, et lancée sur un iPhone. YouTube et TikTok avec un compte, le mode sommeil et le code n'y ont pas encore été essayés.

## Ce qu'elle fait

- **Instagram** : icône Réels retirée, réels fermés une fois le temps du jour écoulé (aucun, 5, 15, 30 ou 60 min), « Pour vous » et Explorer masqués. Suivis, stories, messages et recherche restent ouverts. Un réel reçu en message s'ouvre seul, sans le suivant.
- **YouTube** : Shorts retirés.
- **TikTok** : s'ouvre sur les messages. « Pour toi » et Explorer masqués ; suivis et profils restent ouverts. Une vidéo choisie s'ouvre sans la suivante.
- **Mode sommeil** : les sites sont fermés entre deux heures choisies.
- **Temps passé** par site, sur sept jours.
- **Code posé par un proche** : il verrouille les réglages. Sans le code, 24 h d'attente.

L'app n'envoie rien : ses réglages et la connexion aux sites restent sur le téléphone.

## Limites

- Ce sont les sites, moins complets que les vraies apps.
- Sans Réels ne bloque pas la vraie app Instagram. Il faut la supprimer, puis interdire l'installation d'apps dans Temps d'écran, avec un code posé par un proche : l'app explique comment. Les limites de temps ne conviennent pas, car elles bloquent aussi le site. Safari reste un contournement.
- TikTok : la connexion par téléphone, e-mail ou nom d'utilisateur a plus de chances de marcher que par Google ou Facebook.
- Google peut refuser la connexion à un compte YouTube depuis une app comme celle-ci.
- Avec un compte Apple gratuit, l'app expire au bout de 7 jours et doit être réinstallée.

## Installer

iOS 17 ou plus, avec un Mac et Xcode : [guide pas à pas](../INSTALLER.md#sur-iphone-en-test).

## Le code

- `SansReels/Core` : code, temps, sommeil, adresses. Sans interface, testé par `swift test`, même sous Linux.
- `SansReels/Web/sansreels.js` : ce qui est retiré des sites. **À réparer ici quand Instagram change.**
- `SansReels/App` : l'interface.
- `WebTests` : le script face à un faux Instagram. `npm install && npx playwright install webkit && node test.mjs`

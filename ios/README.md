# Sans Réels pour iPhone (en test)

iOS n'autorise aucune app à modifier l'affichage d'une autre. Cette version ouvre donc les **sites** d'Instagram et de YouTube dans sa propre fenêtre et en retire ce qui se fait défiler sans fin.

> Essayée avec un vrai compte Instagram dans le simulateur, et lancée sur un iPhone. YouTube avec un compte, le mode sommeil et le code n'y ont pas encore été essayés.

## Ce qu'elle fait

- **Instagram** : icône Réels retirée, réels fermés une fois le temps du jour écoulé (aucun, 5, 15, 30 ou 60 min), « Pour vous » et Explorer masqués. Suivis, stories, messages et recherche restent ouverts. Un réel reçu en message s'ouvre seul, sans le suivant.
- **YouTube** : Shorts retirés.
- **Mode sommeil** : les deux sites sont fermés entre deux heures choisies.
- **Temps passé** par site, sur sept jours.
- **Code posé par un proche** : il verrouille les réglages. Sans le code, 24 h d'attente.

L'app n'envoie rien : ses réglages et la connexion aux sites restent sur le téléphone.

## Limites

- Ce sont les sites, moins complets que les vraies apps.
- Sans Réels ne bloque pas la vraie app Instagram. C'est Temps d'écran qui le fait, avec un code posé par un proche : l'app explique comment. Garde Instagram installée, sinon il suffit de la réinstaller. Safari reste un contournement.
- Google peut refuser la connexion à un compte YouTube depuis une app comme celle-ci.
- Avec un compte Apple gratuit, l'app expire au bout de 7 jours et doit être réinstallée.

## Installer

iOS 17 ou plus, avec un Mac et Xcode : ouvre `SansReels.xcodeproj`, choisis ton compte dans *Signing & Capabilities*, remplace `app.sansreels.ios` par un identifiant à toi, branche l'iPhone et lance.

## Le code

- `SansReels/Core` : code, temps, sommeil, adresses. Sans interface, testé par `swift test`, même sous Linux.
- `SansReels/Web/sansreels.js` : ce qui est retiré des sites. **À réparer ici quand Instagram change.**
- `SansReels/App` : l'interface.
- `WebTests` : le script face à un faux Instagram. `npm install && npx playwright install webkit && node test.mjs`

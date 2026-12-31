# What shall we play? · A què juguem?

[English](#english) · [Català](#català)

---

## English

**What shall we play?** is a free, open-source, ad-free Android browser for
public BoardGameGeek collections. You can add several BoardGameGeek usernames
("collections"), sync them, filter across any combination of collections, and
inspect game details. Collections exported from BoardGameGeek as CSV (e.g.
`collection1.csv`) can also be imported directly from the device without using
the API.

### App structure

- **Games**: all games from the collections selected as active on the main
  page, with top-right view mode, search, sort and filter icons. Lists show
  cover thumbnails (or a grey placeholder when no cover is available) and can
  be switched to a cover grid view (3 per row) with basic game info over the
  cover. Search has a clear button. Sorting supports name, number of plays, personal rating, BGG rating,
  BGG rank, acquisition date and date added to the collection.
- **Collections**: browse each collection separately, with its own search,
  sorting and filters.
- **Manage**: add BoardGameGeek users, import CSV files, sync one or all
  collections, and delete collections.
- **Settings**: delete local data and view information about the app. No API
  key is requested from users; the approved application token is embedded in
  the app.

Filters open in a dedicated screen; each value is chosen with a picker dialog
instead of the keyboard. They include: number of players, best with,
recommended for, playing time ranges, publication year, type (board game or
expansion), maximum minimum age, difficulty/weight, BGG rating, personal
rating, number of plays, owned / for trade / wishlist / preordered status, and
category, mechanic and family (multi-select) and designer and publisher
(only values present in the current collection(s), sorted alphabetically). The **Owned** and **Base game**
filters are enabled by default. Filter configurations can be saved with a name
and loaded or deleted later. Synchronization shows batch progress and can be
cancelled.

- Package: `org.aquejuguem.app`
- Version: 1.0.0 (versionCode 1)
- Min SDK: 21, target SDK: 34
- License: GPL-3.0-or-later (see `LICENSE`)
- No analytics, ads, trackers or proprietary dependencies.

### BoardGameGeek XML API compliance

This app uses the BoardGameGeek XML API2 and follows the terms at
<https://boardgamegeek.com/using_the_xml_api> and
<https://boardgamegeek.com/wiki/page/XML_API_Terms_of_Use>:

- **Registration and token**: online synchronization requires an approved
  BoardGameGeek application token sent on HTTPS requests to
  `boardgamegeek.com` (without `www`) as `Authorization: Bearer <token>`.
  The token is not stored in the public repository. Local builds can inject it
  with `BGG_APP_TOKEN=... ./build.sh`; for a public/F-Droid release it must be
  provided when building that release. There is no token field in Settings.
  Tokens are never logged.
- **Request efficiency**: synchronization is always user-initiated (no
  background polling). Responses are cached in the local SQLite database, and
  already-fetched game metadata is reused on later syncs. Game detail requests
  use at most 20 IDs per call. Requests are spaced by at least 5 seconds and
  temporary throttling/queued responses (`202`, `429`, `500`, `503`) are
  retried with backoff, honouring `Retry-After`. The app has no server backend,
  so it minimizes and caches client requests instead.
- **Attribution**: the app credits BoardGameGeek as the data source and
  includes the official **Powered by BGG** logo linked to
  <https://boardgamegeek.com/> in Settings, About and game details.
- **Non-commercial use only**: no ads, payments, analytics or trackers; no
  AI/LLM training is performed with the data. The app never modifies or sends
  data back to BGG.
- **Offline CSV import**: importing a BoardGameGeek collection CSV exported by
  the user works without any API request or token.

The app reads public collections only; it does not store BGG passwords or log in.

### Build

Tested with JDK 17, Android SDK platform 34 and build-tools 34.0.0:

```sh
./build.sh                      # debug-signed APK
BGG_APP_TOKEN="..." ./build.sh  # inject the approved app token
./gradlew assembleRelease       # reproducible unsigned APK for F-Droid
```

Signed APK: `build/AQueJuguem-1.0.0-signed.apk`.  
Unsigned APK: `app/build/outputs/apk/release/app-release-unsigned.apk`.

Gradle 8.0.2 wrapper / AGP 8.1.1. `.fdroid.yml` contains the F-Droid build
metadata and declared anti-features (`NonFreeNet`, `NonFreeAssets`). Fastlane
metadata is included for `en-US`, `ca-ES` and `es-ES` under
`fastlane/metadata/android/`.

### License

GNU General Public License v3.0 or later. Not affiliated with BoardGameGeek.

---

## Català

**A què juguem?** és un navegador lliure, gratuït i sense anuncis per a
Android per consultar col·leccions públiques de BoardGameGeek. Pots afegir
diversos noms d'usuari de BoardGameGeek («col·leccions»), sincronitzar-los,
filtrar jocs entre qualsevol combinació de col·leccions i consultar la fitxa de
cada joc. També pots importar directament des del dispositiu una exportació CSV
de BoardGameGeek (per exemple `collection1.csv`) sense fer servir l'API.

### Estructura de l'aplicació

- **Jocs**: tots els jocs de les col·leccions actives a la pàgina principal,
  amb icones a la part superior dreta per canviar el mode de vista, cercar,
  ordenar i filtrar. Les llistes mostren la portada a l'esquerra (o una caixa
  grisa si no n'hi ha) i es poden canviar a una graella de portades (3 per
  fila) amb informació bàsica sobre la portada. La cerca inclou un botó per
  esborrar el text. L'ordenació
  permet ordenar per nom, nombre de partides, valoració personal, valoració BGG
  i rànquing BGG, data d'adquisició i data d'introducció.
- **Col·leccions**: consulta cada col·lecció per separat, amb la seva pròpia
  cerca, ordenació i filtres.
- **Gestió**: afegeix usuaris de BoardGameGeek, importa fitxers CSV,
  sincronitza una col·lecció o totes i elimina col·leccions.
- **Ajustos**: esborra les dades locals i consulta la informació de
  l'aplicació. No es demana cap clau als usuaris; el token de l'aplicació
  aprovada s'integra dins de l'app.

Els filtres s'obren en una pantalla pròpia i cada valor es selecciona amb una
finestra de selector, sense haver d'escriure amb el teclat. Inclouen: nombre de
jugadors, millor amb, recomanat per a, franges de temps de joc, any de
publicació, tipus (joc de taula o expansió), edat mínima màxima,
dificultat/pes, valoració BGG, valoració personal, nombre de partides i estats
(en propietat, per intercanvi, desitjos i precomanat), i categoria, mecànica i família (selecció múltiple),
dissenyador i editorial (només els valors presents a les col·leccions actuals,
ordenats alfabèticament). El filtre **En propietat** està activat per defecte. La
sincronització mostra el progrés per lots i es pot cancel·lar.

- Identificador: `org.aquejuguem.app`
- Versió: 1.0.0 (versionCode 1)
- SDK mínim: 21, SDK objectiu: 34
- Llicència: GPL-3.0-or-later (veu `LICENSE`)
- Sense analítiques, anuncis, rastrejadors ni dependències privatives.

### Compliment de l'XML API de BoardGameGeek

Aquesta aplicació fa servir l'XML API2 de BoardGameGeek i segueix les condicions
de <https://boardgamegeek.com/using_the_xml_api> i
<https://boardgamegeek.com/wiki/page/XML_API_Terms_of_Use>:

- **Registre i token**: la sincronització en línia requereix un token
  d'aplicació aprovat per BoardGameGeek, enviat en peticions HTTPS a
  `boardgamegeek.com` (sense `www`) amb la capçalera
  `Authorization: Bearer <token>`. El token no es desa al repositori públic.
  Les compilacions locals el poden injectar amb `BGG_APP_TOKEN=... ./build.sh`;
  per a una publicació pública/F-Droid cal proporcionar-lo en compilar aquella
  versió. No hi ha cap camp de clau als Ajustos. Els tokens no s'escriuen mai
  als logs.
- **Estalvi de peticions**: la sincronització sempre l'inicia l'usuari (sense
  polling en segon pla). Les respostes es desen a una base de dades SQLite
  local i les metadades ja descarregades no es tornen a demanar. Les peticions
  de detalls agrupen com a màxim 20 IDs, estan separades per almenys 5 segons i
  reintenten `202`, `429`, `500` i `503` amb espera progressiva i `Retry-After`.
  L'app no té servidor propi, així que redueix i cacheja al màxim les peticions
  des del dispositiu.
- **Atribució**: l'app acredita BoardGameGeek com a font de dades i mostra el
  logotip oficial **Powered by BGG** enllaçat a
  <https://boardgamegeek.com/> als Ajustos, a Quant a l'aplicació i a la fitxa
  del joc.
- **Ús exclusivament no comercial**: sense anuncis, pagaments, analítiques ni
  rastrejadors; les dades no s'usen per entrenar IA/LLM, no es modifiquen ni
  s'envien de tornada a BGG.
- **Importació CSV offline**: importar una exportació CSV de BoardGameGeek
  funciona sense cap petició a l'API ni cap token.

L'app només llegeix col·leccions públiques; no desa contrasenyes de BGG ni
inicia sessió.

### Compilació

Provat amb JDK 17, SDK d'Android 34 i build-tools 34.0.0:

```sh
./build.sh                      # APK signada per a proves
BGG_APP_TOKEN="..." ./build.sh  # injecta el token de l'app aprovada
./gradlew assembleRelease       # APK unsigned reproducible per a F-Droid
```

APK signada: `build/AQueJuguem-1.0.0-signed.apk`.  
APK unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`.

Gradle 8.0.2 wrapper / AGP 8.1.1. `.fdroid.yml` conté les metadades de
compilació per a F-Droid i les antifeatures declarades (`NonFreeNet`,
`NonFreeAssets`). Hi ha metadades Fastlane per a `en-US`, `ca-ES` i `es-ES` a
`fastlane/metadata/android/`.

### Llicència

GNU General Public License v3.0 o posterior. No afiliat a BoardGameGeek.

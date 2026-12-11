# ORACLE — Observatoire des Prédictions du Futur

**ORACLE** est une application Android native en français (Kotlin + Jetpack Compose) conçue pour consulter, filtrer et suivre des prédictions réelles du futur issues de 38 sources suivies — sans compte, sans serveur payant, et 100 % utilisable hors ligne.

Le projet sépare strictement deux choses :
- **L’application Android (`app/`)** : compilée automatiquement en fichier `oracle.apk` signé sur GitHub Releases. Elle n’est à mettre à jour que si le design ou le code change.
- **Le contenu (`content/`)** : publié automatiquement sur GitHub Pages. Ajouter de nouvelles prédictions ou actualiser les cotes Polymarket **ne demande jamais de retélécharger ni de réinstaller l’APK**.

---

## 1. Télécharger le projet et l’envoyer sur GitHub (avec GitHub Desktop)

1. Téléchargez et installez **[GitHub Desktop](https://desktop.github.com/)** puis connectez votre compte GitHub.
2. Sur [github.com](https://github.com), créez un **dépôt public** (par exemple nommé `oracle`).
3. Dans Google AI Studio, téléchargez le projet en **ZIP** et décompressez-le dans un dossier sur votre ordinateur.
4. Dans **GitHub Desktop** :
   - Cliquez sur **File → Add Local Repository…** et choisissez le dossier décompressé (si GitHub Desktop propose « create a repository », acceptez).
   - En bas à gauche, écrivez un message simple (ex. `Version initiale ORACLE`), puis cliquez sur **Commit to main**.
   - Cliquez en haut sur **Publish repository**, choisissez le dépôt public créé, puis validez.

> Si votre dépôt GitHub est déjà connecté directement depuis AI Studio, il vous suffit de synchroniser vos modifications vers la branche `main`.

---

## 2. Mettre à jour le code sans effacer vos lots ajoutés sur GitHub

Si vous avez ajouté des fichiers dans `content/lots/` directement sur le site GitHub (ou que le workflow a mis à jour `content/polymarket-history.json`) :

1. **Avant** de copier de nouveaux fichiers de code sur votre ordinateur, ouvrez **GitHub Desktop** et cliquez sur **Fetch origin**, puis **Pull origin**. Cela récupère tous les lots déjà présents sur GitHub.
2. Remplacez uniquement les fichiers de code modifiés (`app/`, `scripts/`, etc.) **sans supprimer le dossier `content/lots/`**.
3. Vérifiez dans GitHub Desktop qu’aucun ancien fichier `content/lots/*.json` n’apparaît en rouge (supprimé), puis faites **Commit to main** et **Push origin**.

---

## 3. Créer la clé de signature une seule fois et ajouter les secrets GitHub

Pour qu’une nouvelle version de `oracle.apk` s’installe **par-dessus l’ancienne sans jamais désinstaller**, Android exige que tous les APK soient signés avec **exactement la même clé**.

### Étape A — Générer votre clé unique (une seule fois)

Ouvrez un terminal (Invite de commandes Windows ou Terminal Mac/Linux avec Java installé) et exécutez :

```bash
keytool -genkey -v -keystore oracle-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias oracle
```

Répondez aux questions et **notez précieusement** le mot de passe choisi.

> **SAUVEGARDE CRITIQUE** : Copiez le fichier `oracle-release.jks` et vos mots de passe dans un coffre-fort sécurisé (gestionnaire de mots de passe + clé USB). **Ne mettez jamais ce fichier dans le dépôt GitHub.**

### Étape B — Convertir la clé en texte Base64

- **Sur Mac / Linux** :
  ```bash
  base64 -i oracle-release.jks | tr -d '\n' > keystore_base64.txt
  ```
- **Sur Windows (PowerShell)** :
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("oracle-release.jks")) | Set-Content keystore_base64.txt
  ```

### Étape C — Ajouter les 4 secrets sur GitHub

Dans votre dépôt GitHub : **Settings → Secrets and variables → Actions → New repository secret**, créez exactement ces 4 secrets :

| Nom du secret | Valeur à coller |
| :--- | :--- |
| `KEYSTORE_BASE64` | Tout le contenu du fichier `keystore_base64.txt` |
| `KEYSTORE_PASSWORD` | Le mot de passe du keystore choisi à l’étape A |
| `KEY_ALIAS` | `oracle` |
| `KEY_PASSWORD` | Le mot de passe de la clé (identique à l’étape A) |

Une fois enregistrés, supprimez `keystore_base64.txt` de votre ordinateur. Allez dans l’onglet **Actions → Build & Release ORACLE APK → Run workflow** : votre premier `oracle.apk` signé apparaîtra dans **Releases** avec un lien permanent !

---

## 4. Activer GitHub Pages (source : GitHub Actions)

1. Dans votre dépôt GitHub, ouvrez **Settings → Pages**.
2. Sous **Build and deployment → Source**, sélectionnez **GitHub Actions** (et non « Deploy from a branch »).
3. Allez dans l’onglet **Actions → Publish ORACLE Content (GitHub Pages) → Run workflow**.
4. En moins d’une minute, votre page de téléchargement (avec le bouton **Télécharger ORACLE**, le QR code et le guide en 3 étapes) ainsi que `manifest.json` et les fichiers JSON seront en ligne à l’adresse :
   `https://VOTRE-PSEUDO.github.io/VOTRE-DEPOT/`

L’application Android connaît automatiquement cette adresse dès sa compilation sur GitHub : vous n’avez rien à modifier à la main.

---

## 5. Publier un nouveau lot de prédictions (sans réinstaller l’APK)

### Méthode recommandée (depuis Google AI Studio)
Demandez simplement dans AI Studio : *« Va sur les sources et mets à jour les prédictions »* ou *« Ajoute ces prédictions »*. Un nouveau fichier daté est créé dans `content/lots/` (par exemple `content/lots/2027-01-15-veille.json`) sans toucher au code Android.

### Méthode directe sur GitHub
1. Dans votre dépôt GitHub, ouvrez le dossier `content/lots/`.
2. Cliquez sur **Add file → Create new file**.
3. Nommez le fichier avec la date du jour, par exemple `2027-01-15-lot.json`.
4. Collez le JSON du nouveau lot et cliquez sur **Commit changes**.

**Ce qui se passe ensuite automatiquement :**
- Le workflow `Publish ORACLE Content` valide votre JSON (en cas de faute de syntaxe, l’ancienne version reste en ligne sans rien casser).
- Si tout est valide, GitHub Pages est mis à jour en ~1 à 2 minutes.
- À la prochaine réouverture de l’application ORACLE déjà installée sur votre téléphone (ou en touchant **Filtres → Actualiser**), les nouvelles cartes apparaissent avec la pastille **Nouveau** — sans réinstaller l’APK.
- Pour retirer une carte existante dans un nouveau lot, il suffit d’indiquer son `id` avec `"deleted": true`.

---

## 6. Réactiver le workflow programmé si GitHub le suspend

Dans les dépôts publics, GitHub suspend automatiquement les tâches programmées (le rafraîchissement des cotes Polymarket toutes les 3 heures) si aucun commit n’a été fait depuis **60 jours**.

Pour le réactiver en 10 secondes :
1. Ouvrez votre dépôt GitHub → onglet **Actions**.
2. Cliquez à gauche sur **Publish ORACLE Content (GitHub Pages)**.
3. Cliquez sur le bouton jaune **Enable workflow** en haut de la page.

---

## 7. Vérification développeur Android & déclaration de l’application

Android renforce progressivement la vérification des développeurs distribuant des applications en dehors du Play Store (APK directs). Pour assurer une installation fluide à long terme :

1. Consultez la page officielle **[Android Developer Verification](https://developer.android.com/distribute)** avec votre compte Google.
2. Enregistrez votre identité de développeur (compte personnel ou organisation).
3. Déclarez l’identifiant fixe de votre application : **`app.oracle.observatoire`**.
4. Associez l’empreinte **SHA-256** de votre clé `oracle-release.jks` (obtenue avec `keytool -list -v -keystore oracle-release.jks -alias oracle`).

---

## Mention éditoriale

Les prédictions présentées dans ORACLE reflètent exclusivement les propos publiés par leurs auteurs respectifs. ORACLE est un observatoire éditorial neutre : il ne valide aucune prédiction et les cotes issues de Polymarket sont affichées à titre purement informatif, sans aucune incitation à parier.

# NETWATCH — supervision locale du réseau Wi-Fi

NETWATCH est une application de supervision personnelle pour Windows. Le backend Java/Spring Boot et le frontend sont liés à `127.0.0.1` : ils ne sont pas publiés sur le réseau Wi-Fi. L'application ne demande pas de mot de passe Wi-Fi et ne capture pas le contenu des communications.

## Fonctions disponibles

- **Dashboard** : réseau local, passerelle, nombre d'appareils détectés, débit du PC et alertes.
- **Appareils** : adresses IP/MAC, détection et disponibilité. Fabricant et type restent des estimations.
- **Débit réseau** : courbe en direct et mesures réellement lues sur la carte réseau de ce PC.
- **Surveillance** : état observé au dernier scan Nmap et alertes d'apparition/disparition.
- **Historique** : mesures du PC et événements de connexion enregistrés dans MySQL.
- **Paramètres** : valeurs réseau et de service en lecture seule ; les fichiers de configuration sont indiqués ci-dessous.

## Ce que les données signifient

- Les compteurs Windows mesurent le trafic de **ce PC**, pas celui de tout le routeur ou du Wi-Fi.
- Nmap utilise `-sn` pour découvrir des hôtes, sans scan de ports. Un appareil qui ne répond pas peut être absent, en veille ou isolé par le routeur ; l'état est donc une observation du scan.
- Le trafic par appareil et la consommation totale du routeur restent indisponibles tant que le routeur ne fournit pas ces statistiques. La latence/perte ICMP est mesurée depuis ce PC vers la passerelle et 1.1.1.1, mais pas séparément pour chaque appareil. Le modèle exact du routeur Orange TOZ reste à vérifier.
- Le tableau horaire et les valeurs de démonstration sont affichés comme **DÉMO**. En mode réel, une mesure non disponible est indiquée `n/d`.
- En mode DÉMO, l'inventaire et le radar n'affichent aucun appareil fictif. Seuls les exemples d'alertes et les valeurs de débit sont simulés et portent une mention DÉMO.
- Certaines données ne sont connues qu'après le premier cycle de scan/mesure. La découverte est planifiée environ toutes les 60 secondes.

## Prérequis Windows

- Java 21
- Maven 3.10.3 ou version compatible avec le `pom.xml`
- MySQL Server 8.4
- Node.js 22.12 ou plus récent et npm (construction de l'application desktop Electron)
- Nmap et Npcap, avec l'adaptateur Wi-Fi connecté au réseau à surveiller
- Git

Vérifier les outils depuis PowerShell :

```powershell
java -version
mvn -version
node --version
git --version
nmap --version
Get-Service MySQL84
Get-Service npcap
```

## Installation de la base locale

Depuis `C:\Projets\netwatch`, avec le service MySQL démarré :

```powershell
$mysqlExe = 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
$schema = (Resolve-Path .\database\schema.sql).Path.Replace('\', '/')
& $mysqlExe --user=root --password --execute="source $schema"
```

Créer le compte technique local (ce compte n'est pas un compte utilisateur NETWATCH) :

```powershell
$createUser = (Resolve-Path .\database\create-app-user.sql).Path.Replace('\', '/')
& $mysqlExe --user=root --password --database=netwatch --execute="source $createUser"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\database\configure-local-db.ps1
$grants = (Resolve-Path .\database\grant-collector-permissions.sql).Path.Replace('\', '/')
& $mysqlExe --user=root --password --database=netwatch --execute="source $grants"
```

Le script `configure-local-db.ps1` génère un nouveau secret pour `netwatch_app` et l'écrit dans `backend\src\main\resources\application-local.properties`. Ce fichier est ignoré par Git. Ne colle pas ses secrets dans un message et ne les ajoute pas au dépôt. Le compte technique n'a que les droits SQL nécessaires à la lecture et à la collecte. `database\seed-demo.sql` est réservé aux essais de démonstration et ne sert pas aux mesures réelles.

## Démarrer NETWATCH

Ouvrir deux terminaux PowerShell à la racine du dépôt.

**Terminal 1 — backend** :

```powershell
mvn -f backend\pom.xml clean compile
mvn -f backend\pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

Si `mvn` n'est pas reconnu dans cette session, utiliser le Maven installé dans le profil Windows :

```powershell
& "$env:LOCALAPPDATA\Programs\Apache\apache-maven-3.10.3\bin\mvn.cmd" -f backend\pom.xml spring-boot:run '-Dspring-boot.run.profiles=local'
```

**Terminal 2 — interface** :

```powershell
node frontend\server.js
```

Ouvrir ensuite `http://127.0.0.1:5500`. Arrêter chaque serveur avec `Ctrl+C` dans son terminal.

## Application desktop Windows

NETWATCH peut aussi s'ouvrir dans sa propre fenêtre, sans navigateur ni terminal visible. Le serveur Spring Boot sert alors l'interface et son API sur `127.0.0.1:8080`. Electron lance le backend au démarrage de la fenêtre et l'arrête quand l'application se ferme.

Prérequis sur ce PC : Java 21, Maven 3.10.3, Node.js/npm, MySQL 8.4 démarré et Nmap/Npcap. La première version utilise le Java et le service MySQL déjà installés ; le dossier desktop portable ne les embarque pas.

Lancement de la fenêtre pendant le développement : `npm install`, puis `npm run desktop:start`.

Création de l'application Windows portable : `npm run desktop:make`. Le programme se trouve dans `out/NETWATCH/NETWATCH.exe`.

Pour l'installer dans ton profil utilisateur et créer les raccourcis Bureau/menu Démarrer : `npm run desktop:install`. Aucun droit administrateur n'est requis. Pour supprimer l'application et ses raccourcis : `npm run desktop:uninstall`. Le programme installé est copié sous `%LOCALAPPDATA%\Programs\NETWATCH`.

Le script construit le JAR Spring Boot avec le profil Maven `desktop`, qui exclut `application-local.properties` de l'archive. Si ce fichier existe dans le projet et que la configuration NETWATCH n'existe pas encore, le script en copie le contenu localement vers `%APPDATA%\NETWATCH\application-local.properties` sans l'afficher ; le fichier n'est pas inclus dans le dossier distribué ni dans Git. Les journaux du backend se trouvent dans `%APPDATA%\NETWATCH\logs\backend.log`.

Avant le premier lancement, arrête un éventuel backend déjà lancé sur le port 8080. L'application desktop est liée à la boucle locale uniquement. Si Java est absent ou MySQL arrêté, elle affiche une erreur ou le mode DÉMO ; elle ne publie pas l'API sur le Wi-Fi.

## Contrôler le backend avant l'interface

```powershell
Invoke-RestMethod http://127.0.0.1:8080/api/health | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8080/api/network/status | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8080/api/network/quality | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8080/api/devices | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8080/api/traffic/live | ConvertTo-Json
Invoke-RestMethod 'http://127.0.0.1:8080/api/traffic/history?limit=10' | ConvertTo-Json
Invoke-RestMethod 'http://127.0.0.1:8080/api/connections?limit=10' | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8080/api/alerts | ConvertTo-Json
```

`/api/health` doit indiquer `backend: UP` et `database: UP`. Endpoints de lecture :

| Endpoint | Données |
|---|---|
| `GET /api/health` | Disponibilité du backend et de MySQL |
| `GET /api/network/status` | Interface active, CIDR, IP locale et passerelle |
| `GET /api/network/quality` | Mesures ICMP courantes de latence/perte vers la passerelle et Internet |
| `GET /api/devices` | Appareils connus par NETWATCH |
| `GET /api/devices/{id}` | Fiche d'un appareil |
| `GET /api/traffic/live` | Dernière mesure du PC local |
| `GET /api/traffic/history?limit=100` | Historique borné des mesures du PC |
| `GET /api/connections?limit=100` | Historique borné des détections |
| `GET /api/alerts` | Alertes enregistrées |

La qualité réseau utilise `ping.exe` depuis ce PC : quatre sondes ICMPv4 vers la passerelle et la cible Internet numérique `1.1.1.1`, environ toutes les 60 secondes (délai maximal configuré : 1,2 s par sonde). La mesure inclut latence moyenne/minimum/maximum et perte calculée sur ces tentatives. Elle reste en mémoire jusqu'au prochain cycle et n'est pas encore historisée dans MySQL. Certains équipements filtrent ICMP : « aucune réponse » n'établit donc pas à elle seule que la connexion Internet est coupée. La cible, le nombre de sondes, l'intervalle et le délai sont réglables dans `application.properties`.

## Dépannage

### Impossible de joindre `127.0.0.1:8080`

Vérifier que le premier terminal affiche le démarrage de Spring Boot sur le port 8080. Vérifier aussi `java -version` et `mvn -version`. Le frontend ne démarre pas le backend automatiquement.

### Backend UP, mais `database: DOWN`

Vérifier `Get-Service MySQL84`, le profil `local`, puis l'existence du fichier `application-local.properties` et les droits du compte `netwatch_app`. Ne publie jamais le contenu de ce fichier. Après un changement de secret, redémarrer le backend.

### Le navigateur indique backend déconnecté ou erreur CORS

Servir la page avec `node frontend\server.js` et utiliser exactement `http://127.0.0.1:5500`. Ne pas ouvrir `index.html` en `file://` et ne pas utiliser un autre port sans aligner `netwatch.cors.allowed-origin` dans `application.properties`.

### Nmap ne trouve pas les autres appareils

Vérifier `nmap --version`, `Get-Service npcap`, la connexion au bon Wi-Fi et les messages du terminal backend. Selon l'adaptateur et le profil réseau, Nmap peut nécessiter un terminal administrateur. Ne désactive pas le pare-feu Windows et n'ajoute pas de règle entrante pour NETWATCH : le serveur écoute uniquement en boucle locale. Le Wi-Fi invité ou l'isolation des clients du routeur peuvent empêcher la découverte des autres appareils.

### Le port est déjà pris

Le backend utilise `127.0.0.1:8080`, le frontend `127.0.0.1:5500`. Fermer le serveur NETWATCH déjà lancé ou identifier le programme qui occupe le port avant de modifier la configuration.

## Sécurité et confidentialité

- Aucun écran de connexion applicatif : NETWATCH est prévu pour un seul utilisateur sur ce PC.
- Spring Boot est lié à `127.0.0.1`. Ne change pas cette adresse et ne crée pas de règle de pare-feu pour le publier sur le Wi-Fi sans mettre en place authentification et protections API.
- Le backend n'intercepte pas les paquets de contenu et ne lit ni mots de passe Wi-Fi, ni messages, ni fichiers des appareils.
- Les sondes ICMP mesurent uniquement le trajet aller-retour depuis le PC vers la passerelle et `1.1.1.1`. Elles n'identifient pas le débit global du Wi-Fi et ne remplacent pas une mesure par routeur.
- Les informations d'appareils du Wi-Fi domestique ne doivent pas figurer dans une capture ou un dépôt public sans anonymisation.
- Si un secret est exposé ou ajouté à Git, le renouveler immédiatement.

## Dépôt et suivi

Architecture : [`docs/architecture.md`](docs/architecture.md). Suivi des phases et décisions : [`PROGRESS.md`](PROGRESS.md). Les fichiers `application-local.properties`, `.env` et les sorties compilées sont exclus de Git.

Avant un commit, contrôler `git status --short` et vérifier qu'aucun secret ni export d'appareils réels n'est ajouté. Exemple de message pour cette étape : `feat: afficher historique et surveillance réseau`.

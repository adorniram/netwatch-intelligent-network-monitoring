# Architecture de NETWATCH

## Vue d'ensemble

```mermaid
flowchart LR
  PC[Windows · carte Wi-Fi] -->|compteurs d'octets| Collector[Collecteur Java planifié]
  PC -->|sondes ICMP planifiées| Quality[Passerelle et cible Internet]
  Collector -->|nmap -sn| Nmap[Nmap · découverte sans ports]
  Collector -->|mesures et événements| DB[(MySQL local)]
  API[API REST Spring Boot · 127.0.0.1:8080] --> DB
  UI[Interface HTML/CSS/JavaScript · 127.0.0.1:5500] -->|HTTP · CORS local| API
  UI --> Browser[Navigateur sur ce PC]
  Desktop[Fenêtre Electron] -->|UI + API, même origine| API
```

NETWATCH observe le sous-réseau auquel l'ordinateur est connecté. Il n'est pas installé sur le routeur et n'analyse pas le contenu des communications. Le backend écoute uniquement sur la boucle locale. En développement, l'interface statique utilise le port 5500 ; dans l'application desktop, Spring Boot sert l'interface et l'API depuis le port 8080. Aucun client du Wi-Fi ne peut appeler l'API.

## Backend Java

- `scanner/LocalNetworkDetector` repère l'interface choisie par la route IPv4, son adresse, son masque et la passerelle.
- `scanner/NmapScanner` exécute `nmap -sn`, lit son XML et refuse les entités externes. Le scan ne demande pas de ports.
- `scanner/WindowsNetworkCounterReader` lit les compteurs cumulés reçus/envoyés de la carte sélectionnée via PowerShell et `Get-NetAdapterStatistics`.
- `service/NetworkQualityService` mesure la latence et la perte de sondes ICMPv4 vers la passerelle et la cible IPv4 configurée. Il lance `ping.exe` avec des arguments séparés, sans shell, puis conserve le dernier résultat en mémoire.
- `service/NetworkDataCollector` enregistre les mesures locales et lance une découverte réseau environ toutes les 60 secondes. L'intervalle mesuré est stocké pour calculer le débit à partir des compteurs cumulés.
- `controller`, `service`, `repository` et `model` séparent HTTP, règles de service, SQL et formats JSON.
- `controller/HealthController` distingue l'API disponible de MySQL disponible. Les erreurs détaillées restent dans les logs ; la réponse HTTP n'expose pas les secrets SQL.

## Frontend

`frontend/server.js` sert uniquement les fichiers statiques en mode navigateur et n'accepte que les méthodes GET/HEAD. Maven copie également `frontend/index.html`, `css/` et `js/` dans `classpath:/static` pour les intégrer au JAR desktop. `frontend/js/app.js` utilise l'API relative dans la fenêtre desktop et `127.0.0.1:8080` avec Live Server. En DÉMO, aucun appareil fictif ne figure dans l'inventaire ou le radar.

`desktop/main.cjs` lance le JAR comme processus enfant, attend `/api/health`, puis ouvre une fenêtre Electron sécurisée sans accès Node.js depuis le frontend. La fenêtre bloque la navigation vers une origine externe. À la fermeture, Electron arrête le backend. Le script desktop assemble le binaire Electron, l'interface et le JAR ; le profil Maven `desktop` exclut le fichier des secrets locaux.

Le menu offre six vues : Dashboard, Appareils, Débit réseau, Surveillance, Historique et Paramètres. Les KPI de latence/perte et la vue Surveillance montrent des mesures ICMP depuis le PC vers Internet et la passerelle. Le débit par appareil reste `n/d` tant que le routeur ne fournit pas ces compteurs. Le placement des appareils sur le radar est illustratif, pas une mesure de distance ou de latence.

## Base MySQL

| Table | Rôle |
|---|---|
| `devices` | Dernière identité observée et état au dernier scan |
| `connections` | Débuts et fins des périodes de détection |
| `traffic_measurements` | Octets reçus/envoyés, intervalle, portée et source |
| `alerts` | Événements d'apparition/disparition et alertes |

`record_origin` distingue les lignes LIVE des lignes DEMO. Les requêtes des vues réelles filtrent les enregistrements LIVE.

## Limites de mesure

- Les compteurs Windows agrègent le trafic du PC sur l'interface choisie ; ils ne donnent pas la consommation du routeur.
- `nmap -sn` donne une observation de découverte. Le routeur peut masquer des clients (réseau invité/isolation) et un appareil en veille peut ne pas répondre.
- L'API ne récupère pas les statistiques client du routeur et ne fait pas de capture de contenu. SNMP, API constructeur ou compteurs routeur pourront être ajoutés après identification de l'interface du routeur Orange TOZ.
- L'adresse publique n'est pas encore mesurée. La latence et la perte ICMP sont mesurées à intervalles réguliers, conservées seulement en mémoire et non encore historisées dans MySQL. Un filtrage ICMP peut produire « aucune réponse » sans prouver une coupure Internet.
- La page Paramètres présente la configuration courante ; elle ne réécrit pas encore les fichiers de configuration.

## Ports et configuration

- Backend : `server.address` et `server.port` dans `backend/src/main/resources/application.properties`.
- Origine CORS autorisée pour Live Server : `netwatch.cors.allowed-origin`, dans ce même fichier. Le desktop utilise la même origine pour l'interface et l'API.
- Frontend : hôte/port du serveur statique dans `frontend/server.js`.
- Identifiants MySQL locaux : `backend/src/main/resources/application-local.properties`, ignoré par Git.
- Configuration MySQL desktop : `%APPDATA%\NETWATCH\application-local.properties`, hors du dépôt et du dossier portable.
- Lancement desktop de développement : `npm run desktop:start` ; construction du dossier portable Windows x64 : `npm run desktop:make` ; exécutable sous `out/NETWATCH/NETWATCH.exe`.
- Installation locale avec raccourcis : `npm run desktop:install` ; suppression de l'application installée : `npm run desktop:uninstall`.

# Architecture de NETWATCH

## Vue d'ensemble

```mermaid
flowchart LR
  PC[Windows · carte Wi-Fi] -->|compteurs d'octets| Collector[Collecteur Java planifié]
  Collector -->|nmap -sn| Nmap[Nmap · découverte sans ports]
  Collector -->|mesures et événements| DB[(MySQL local)]
  API[API REST Spring Boot · 127.0.0.1:8080] --> DB
  UI[Interface HTML/CSS/JavaScript · 127.0.0.1:5500] -->|HTTP · CORS local| API
  UI --> Browser[Navigateur sur ce PC]
```

NETWATCH observe le sous-réseau auquel l'ordinateur est connecté. Il n'est pas installé sur le routeur et n'analyse pas le contenu des communications. Le serveur et les deux pages locales écoutent sur la boucle locale ; aucun client du Wi-Fi ne peut appeler l'API.

## Backend Java

- `scanner/LocalNetworkDetector` repère l'interface choisie par la route IPv4, son adresse, son masque et la passerelle.
- `scanner/NmapScanner` exécute `nmap -sn`, lit son XML et refuse les entités externes. Le scan ne demande pas de ports.
- `scanner/WindowsNetworkCounterReader` lit les compteurs cumulés reçus/envoyés de la carte sélectionnée via PowerShell et `Get-NetAdapterStatistics`.
- `service/NetworkDataCollector` enregistre les mesures locales et lance une découverte réseau environ toutes les 60 secondes. L'intervalle mesuré est stocké pour calculer le débit à partir des compteurs cumulés.
- `controller`, `service`, `repository` et `model` séparent HTTP, règles de service, SQL et formats JSON.
- `controller/HealthController` distingue l'API disponible de MySQL disponible. Les erreurs détaillées restent dans les logs ; la réponse HTTP n'expose pas les secrets SQL.

## Frontend

`frontend/server.js` sert uniquement les fichiers statiques et n'accepte que les méthodes GET/HEAD. `frontend/js/app.js` utilise l'API locale, échappe les valeurs dynamiques avant insertion HTML et signale le mode DÉMO lorsque les données réelles sont indisponibles. En DÉMO, aucun appareil fictif ne figure dans l'inventaire ou le radar. L'interface n'a pas de dépendance npm et ne télécharge pas de police externe.

Le menu offre six vues : Dashboard, Appareils, Débit réseau, Surveillance, Historique et Paramètres. Le débit par appareil, la latence et la perte de paquets restent `n/d` tant qu'une source ne mesure pas ces valeurs. Le placement des appareils sur le radar est illustratif, pas une mesure de distance ou de latence.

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
- L'adresse publique, la latence moyenne et la perte de paquets ne sont pas encore mesurées. Elles ne sont pas remplacées par des estimations silencieuses.
- La page Paramètres présente la configuration courante ; elle ne réécrit pas encore les fichiers de configuration.

## Ports et configuration

- Backend : `server.address` et `server.port` dans `backend/src/main/resources/application.properties`.
- Origine CORS autorisée : `netwatch.cors.allowed-origin`, dans ce même fichier.
- Frontend : hôte/port du serveur statique dans `frontend/server.js`.
- Identifiants MySQL locaux : `backend/src/main/resources/application-local.properties`, ignoré par Git.

# NETWATCH, journal du projet

## Décisions
- 16/12/2026 : accès libre, aucune authentification
- Serveur local uniquement (127.0.0.1) au départ
- Réseau : <CIDR-WIFI-LOCAL>, passerelle <IP-PASSERELLE>, FAI local
- 17/12/2026 : vérification locale — Windows 11 Professionnel, Java/Javac 21, VS Code, Git 2.56.1, Nmap 7.80 avec Npcap
- 17/12/2026 : Wi-Fi actif — PC <IP-PC-LOCAL>/24, passerelle IPv4 <IP-PASSERELLE> (passerelle IPv6 <PASSERELLE-IPv6>)
- 17/12/2026 : Maven et MySQL étaient absents du PATH lors de l'inventaire initial
- 17/12/2026 : Maven 3.10.3 installé dans le profil utilisateur et ajouté au PATH utilisateur (archive officielle vérifiée SHA-512)
- 17/12/2026 : MySQL Server 8.4.9 installé et configuré ; service Windows MySQL84 confirmé en cours d'exécution
- 17/12/2026 : application prévue pour un seul utilisateur local, sans écran de connexion ni comptes applicatifs ; API de supervision locale conservée
- 17/12/2026 : scanner compilé et exécuté ; une découverte a retourné la passerelle, le PC et 4 autres hôtes sur <CIDR-WIFI-LOCAL>
- 17/12/2026 : un nouvel essai après changement de page de codes a fait échouer Nmap 7.80 avec une assertion Windows (code -1073740791) ; l'exécution suivante sans changement de page de codes a réussi
- 17/12/2026 : nouvelle exécution sans changement de page de codes réussie ; six hôtes détectés, phase 3 validée
- 17/12/2026 : phase 4 — ajout d'un moniteur console des compteurs Windows Wi-Fi, affichant le débit reçu/envoyé du PC en Mbps ; compilation et échantillons de mesure réussis
- 17/12/2026 : phase 5 — schema.sql préparé pour devices, connections, traffic_measurements et alerts avec contraintes/index ; seed-demo.sql contient exclusivement des données marquées DEMO et des adresses réservées à la documentation
- 17/12/2026 : import de schema.sql terminé sans erreur après correction ON DELETE RESTRICT ; SHOW TABLES confirme alerts, connections, devices et traffic_measurements ; phase 5 validée
- 17/12/2026 : phase 6 — API Spring Boot 4.2.1 et endpoints GET créés ; compile réussi, backend UP et statut réseau vérifiés sur 127.0.0.1:8080
- 17/12/2026 : compte SQL local netwatch_app@localhost créé/renouvelé ; secret généré localement par configure-local-db.ps1 et enregistré sans affichage dans application-local.properties ignoré par Git
- 17/12/2026 : /api/health confirme backend=UP/database=UP ; les endpoints network/status, devices, traffic/live, traffic/history et alerts répondent ; devices/{id} retourne 404 si l'appareil n'existe pas
- 17/12/2026 : /api/traffic/history renvoyait 500 car le nom du paramètre n'était pas explicite ; corrigé avec @RequestParam(name="limit") et validé
- 17/12/2026 : phase 7 — NETWATCH.html intégré comme frontend/index.html, styles et JavaScript séparés ; mapping aligné sur les réponses API, données fictives clairement signalées, rendus dynamiques échappés
- 17/12/2026 : dashboard servi sur 127.0.0.1:5500 ; HTML/CSS/JS répondent 200 et l'API autorise l'origine CORS 127.0.0.1:5500 ; backend et MySQL UP

## Phases
- [x] 1. Environnement (Java 21, Maven 3.10.3 et MySQL 8.4.9 installés ; service MySQL actif)
- [x] 2. Identification du réseau (via ipconfig)
- [x] 3. Moteur de détection (six hôtes détectés sur le Wi-Fi)
- [x] 4. Débit (compteurs Windows reçus/envoyés mesurés sur l'interface Wi-Fi locale)
- [x] 5. Base de données (schéma importé dans MySQL 8.4)
- [x] 6. Serveur Spring Boot (API compilée, MySQL connecté et endpoints GET vérifiés)
- [x] 7. Dashboard (six vues reliees aux donnees API, controles HTTP/CORS et compilation reussis ; verification visuelle manuelle en attente)
- [x] 8. Tests Wi-Fi (backend/MySQL UP, scan Nmap et collecte du PC actifs, API/CORS verifiés, capture navigateur en mode réel confirmée)

## Problèmes rencontrés
- 17/12/2026 : premier import MySQL arrêté sur chk_traffic_scope_device : MySQL refuse ON DELETE SET NULL car device_id est aussi utilisé par un CHECK. Corrigé en ON DELETE RESTRICT ; import et vérification SHOW TABLES terminés.

## Prochaine étape
Phase 6 terminée. Ouvrir http://127.0.0.1:5500 pour valider visuellement le dashboard. Le modèle exact du routeur Orange TOZ et l'accès à son interface d'administration restent à confirmer avant d'évaluer ses statistiques.

## Mise à jour — validation de la phase 8 en cours (17/12/2026)
- Installation confirmée : Nmap 7.993 et service Npcap actif.
- Le collecteur planifié enregistre le trafic du PC depuis les compteurs Windows et conserve les appareils détectés ainsi que les alertes en base.
- Une compilation Maven propre a révélé une variable `network` hors portée dans `NetworkDataCollector.persistScan`. Correction : transmettre `NetworkInfo` à `persistScan(found, network)`. `mvn clean compile` réussit après correction.
- Validation API : `/api/health`, `/api/network/status`, `/api/devices`, `/api/devices/{id}`, `/api/traffic/live`, `/api/traffic/history` et `/api/alerts` répondent en HTTP 200 ; backend et MySQL sont UP. La source de mesure du débit est `WINDOWS_COUNTER`.
- Validation interface : `/`, `css/styles.css` et `js/app.js` répondent en HTTP 200 ; CORS autorise `http://127.0.0.1:5500`. `node --check frontend/js/app.js` réussit.
- Limite actuelle : le débit observé est celui du PC local. Le débit global et le trafic par appareil nécessitent une fonctionnalité/statistique fournie par le routeur Orange TOZ, encore à vérifier.
- Phases 7 et 8 restent en attente du contrôle visuel dans le navigateur : ouvrir `http://127.0.0.1:5500`, vérifier l'indicateur backend connecté, les appareils et les mesures réelles, puis signaler le résultat ou l'erreur.
- Serveurs laissés actifs pour la vérification : backend `127.0.0.1:8080`, interface `127.0.0.1:5500`.

## Mise a jour — phase 8, integration des vues (17/12/2026)
- Remplacement des anciens ecrans placeholders par six vues : Dashboard, Appareils, Debit reseau, Surveillance, Historique et Parametres (lecture seule).
- Ajout de GET /api/connections et GET /api/traffic/summary?hours=... ; le resume interroge les mesures LIVE sur toute la periode demandee jusqu'a 30 jours, sans tronquer les totaux a l'historique d'affichage.
- Selecteur de consommation : 1 h, 6 h, 24 h, 7 j et 30 j. Le detail montre les 100 mesures les plus recentes ; l'agregat vient de MySQL.
- Ajout de README.md et docs/architecture.md avec demarrage Windows, API, configuration, limites et depannage. package.json ne declare plus de dependance npm inutile ; les polices externes ont ete retirees.
- Verification : mvn clean compile et npm run check reussis ; tous les endpoints REST, dont connections et les resumes 1 h/30 j, repondent en HTTP 200 ; CORS autorise le frontend local ; backend et MySQL UP.
- Rendu graphique visuel non controle : l'environnement a bloque le lancement de navigateur. La validation finale de phase 8 attend une verification manuelle sur http://127.0.0.1:5500.
## Mise a jour — confusion entre maquette et application (17/12/2026)
- La capture utilisateur correspond a la maquette statique `NETWATCH.html` des telechargements : elle contient le badge `Mode démo, serveur non connecté`, des appareils de demonstration et l'entree `Statistiques`. Ces libelles n'existent pas dans la navigation du frontend courant.
- Correction preventive du mode DÉMO de l'application : aucun appareil simulé n'est injecté dans le radar, l'inventaire ou l'historique ; vitesse/consommation simulées portent la mention DÉMO ; latence et perte de paquets restent `n/d`.
- README et architecture précisent cette règle. `npm run check` passe ; l'API locale et MySQL sont UP et `/api/devices` fournit les données de détection.
- Pour valider l'application, utiliser `http://127.0.0.1:5500/` et faire Ctrl+F5 ; ne pas ouvrir `la maquette NETWATCH.html telechargee`.

## Mise a jour — retour sur la capture reelle (17/12/2026)
- La capture de l'utilisateur confirme l'acces a la version courante sur le port 5500 : backend et MySQL connectes, mesures du PC visibles, aucun appareil DÉMO dans le radar/inventaire.
- Sur la capture, 6 des 10 enregistrements LIVE sont en ligne ; les autres sont des appareils decouverts precedemment mais non detectes au dernier scan. `Inconnu` signifie que Nmap ne connait pas leur identite, pas qu'ils sont fictifs. Les positions des points restent illustratives.
- Correction du rendu faible debit : echelle de courbe adaptee au pic recent. La consommation affiche maintenant Ko/Mo/Go selon le volume au lieu d'arrondir un petit volume a 0,0 Go.
- Validation apres correction : `npm run check` reussi ; backend/MySQL UP ; API devices et resume 1 h repondent avec mesures LIVE.
## Correction IDE Java/Maven (17/12/2026)
- `NetworkDataCollector` : clarification de surcharge JdbcTemplate par `RowCallbackHandler`; la lambda traite la ligne courante, sans appeler `ResultSet.next()`.
- CORS : introduction de `CorsProperties` (`@ConfigurationProperties`) et du `spring-boot-configuration-processor` optionnel pour générer les métadonnées reconnues par l'IDE.
- Validation : `mvn clean compile` réussit, métadonnées `netwatch.cors.allowed-origin` générées, API/MySQL UP, CORS frontend conforme et scan Nmap exécuté après redémarrage.
- Après modification du POM, VS Code doit recharger son modèle Maven via `Java: Update Project Configuration` si les avertissements de cache restent affichés.

## Amélioration — mesure réelle de latence et perte ICMP (17/12/2026)
- Ajout de sondes ICMPv4 réelles vers la passerelle détectée et la cible IPv4 configurable `1.1.1.1`, quatre essais toutes les 60 secondes.
- L'API `GET /api/network/quality` expose l'état, les réponses reçues, la perte, ainsi que les latences moyenne/minimum/maximum. Les résultats restent en mémoire ; pas d'historique MySQL ajouté dans cette étape.
- Dashboard et vue Surveillance affichent ces mesures et signalent qu'une absence de réponse peut venir d'un filtrage ICMP. Les valeurs ne sont pas simulées.
- La cible est contrôlée comme IPv4 numérique puis passée en argument direct à `ping.exe` (aucun shell). Délai configurable : 1,2 seconde par sonde ; droits administrateur non nécessaires pour ping Windows.
- Validation : `mvn clean compile`, `npm run check`, backend et MySQL UP ; le nouvel endpoint répond et a reçu les quatre sondes vers chaque cible pendant le relevé contrôlé.
- Le navigateur doit actualiser la page avec Ctrl+F5 pour charger les nouveaux KPI et la table Surveillance ; validation visuelle finale par l'utilisateur encore attendue.
- Référence exacte du routeur Orange TOZ toujours attendue pour étudier ses compteurs SNMP ou par appareil.

## Application desktop Windows (18/12/2026)
- Ajout d'une fenêtre Electron qui lance le JAR Spring Boot, attend `/api/health`, sert l'interface depuis le backend, puis arrête le processus Java à la fermeture.
- Maven copie l'interface dans le JAR sous `static/`. Le profil `desktop` exclut `application-local.properties` ; la configuration est conservée dans `%APPDATA%\NETWATCH`.
- Construction vérifiée : `npm run desktop:make` produit `out/NETWATCH/NETWATCH.exe` et ses ressources Electron/backend. `npm run desktop:install` copie l'application dans le profil utilisateur et crée les raccourcis Bureau/menu Démarrer ; aucune élévation administrateur.
- Le JAR empaqueté contient l'interface et ne contient pas `application-local.properties`. L'audit npm ne signale aucune vulnérabilité avec le seul paquet de développement Electron.
- Validation sur l'application installée : fenêtre « NETWATCH » ouverte, racine UI HTTP 200, API backend UP, MySQL UP. La config SQL et le journal restent hors du dépôt.
- Pour lancer depuis VS Code, le script enlève `ELECTRON_RUN_AS_NODE` injecté par l'environnement, qui empêchait la création de la fenêtre.

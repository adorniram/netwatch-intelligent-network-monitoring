-- À exécuter une seule fois comme administrateur MySQL après l'import de schema.sql.
-- MySQL affiche le mot de passe généré : copie-le directement dans
-- backend/src/main/resources/application-local.properties sans le partager.
CREATE USER 'netwatch_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT ON netwatch.* TO 'netwatch_app'@'localhost';

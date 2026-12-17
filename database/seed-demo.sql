-- Données fictives destinées à la démonstration et au développement uniquement.
-- Les adresses utilisent TEST-NET-1 et ne décrivent aucun appareil réel.
USE netwatch;

-- Permet de rejouer ce script sans dupliquer les données de démonstration.
-- Les lignes LIVE ne sont jamais supprimées ici.
DELETE FROM alerts WHERE record_origin = 'DEMO';
DELETE FROM traffic_measurements WHERE record_origin = 'DEMO';
DELETE FROM connections WHERE record_origin = 'DEMO';
DELETE FROM devices WHERE record_origin = 'DEMO';

INSERT INTO devices (
  ip_address, mac_address, hostname, vendor_estimated, device_type_estimated,
  is_online, first_seen, last_seen, record_origin
) VALUES (
  '192.0.2.20', '02:00:00:00:00:20', 'DEMO-PC', 'Inconnu', 'COMPUTER',
  TRUE, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3), 'DEMO'
);

SET @demo_device_id = LAST_INSERT_ID();

INSERT INTO connections (
  device_id, detected_by, connected_at, record_origin
) VALUES (
  @demo_device_id, 'NMAP', UTC_TIMESTAMP(3), 'DEMO'
);

INSERT INTO traffic_measurements (
  scope, device_id, received_bytes, sent_bytes, interval_ms,
  measured_at, measurement_source, record_origin
) VALUES (
  'LOCAL_PC', NULL, 524288, 131072, 1000,
  UTC_TIMESTAMP(3), 'DEMO', 'DEMO'
);

INSERT INTO alerts (
  alert_type, severity, device_id, message, occurred_at, record_origin
) VALUES (
  'DEVICE_APPEARED', 'INFO', @demo_device_id,
  '[DÉMO] Un appareil fictif est apparu.', UTC_TIMESTAMP(3), 'DEMO'
);

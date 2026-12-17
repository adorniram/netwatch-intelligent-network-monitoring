-- NETWATCH : schéma local MySQL 8.4.
-- Les horodatages DATETIME sont écrits en UTC par l'application.

CREATE DATABASE IF NOT EXISTS netwatch
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE netwatch;

CREATE TABLE IF NOT EXISTS devices (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  ip_address VARCHAR(45) NOT NULL,
  mac_address CHAR(17) NULL,
  hostname VARCHAR(255) NULL,
  vendor_estimated VARCHAR(128) NULL,
  device_type_estimated ENUM(
    'COMPUTER', 'SMARTPHONE', 'TABLET', 'TV', 'ROUTER', 'UNKNOWN'
  ) NOT NULL DEFAULT 'UNKNOWN',
  is_online BOOLEAN NOT NULL DEFAULT FALSE,
  first_seen DATETIME(3) NOT NULL,
  last_seen DATETIME(3) NOT NULL,
  record_origin ENUM('LIVE', 'DEMO') NOT NULL DEFAULT 'LIVE',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_devices_ip (ip_address),
  KEY idx_devices_mac (mac_address),
  KEY idx_devices_online (is_online),
  KEY idx_devices_origin (record_origin)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS connections (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  device_id BIGINT UNSIGNED NOT NULL,
  detected_by ENUM('NMAP', 'ROUTER', 'ARP', 'MANUAL') NOT NULL,
  connected_at DATETIME(3) NOT NULL,
  disconnected_at DATETIME(3) NULL,
  record_origin ENUM('LIVE', 'DEMO') NOT NULL DEFAULT 'LIVE',
  PRIMARY KEY (id),
  KEY idx_connections_device_time (device_id, connected_at),
  KEY idx_connections_open (device_id, disconnected_at),
  CONSTRAINT fk_connections_device FOREIGN KEY (device_id)
    REFERENCES devices (id) ON DELETE CASCADE,
  CONSTRAINT chk_connections_time CHECK (
    disconnected_at IS NULL OR disconnected_at >= connected_at
  )
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS traffic_measurements (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  scope ENUM('LOCAL_PC', 'ROUTER_TOTAL', 'DEVICE') NOT NULL,
  device_id BIGINT UNSIGNED NULL,
  received_bytes BIGINT UNSIGNED NOT NULL,
  sent_bytes BIGINT UNSIGNED NOT NULL,
  interval_ms INT UNSIGNED NOT NULL,
  measured_at DATETIME(3) NOT NULL,
  measurement_source ENUM('WINDOWS_COUNTER', 'ROUTER', 'DEMO') NOT NULL,
  record_origin ENUM('LIVE', 'DEMO') NOT NULL DEFAULT 'LIVE',
  PRIMARY KEY (id),
  KEY idx_traffic_time (measured_at),
  KEY idx_traffic_device_time (device_id, measured_at),
  KEY idx_traffic_scope_time (scope, measured_at),
  CONSTRAINT fk_traffic_device FOREIGN KEY (device_id)
    REFERENCES devices (id) ON DELETE RESTRICT,
  CONSTRAINT chk_traffic_scope_device CHECK (
    (scope = 'DEVICE' AND device_id IS NOT NULL)
    OR (scope <> 'DEVICE' AND device_id IS NULL)
  ),
  CONSTRAINT chk_traffic_interval CHECK (interval_ms > 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS alerts (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  alert_type ENUM(
    'DEVICE_APPEARED', 'DEVICE_DISAPPEARED', 'NETWORK_DOWN', 'HIGH_LATENCY'
  ) NOT NULL,
  severity ENUM('INFO', 'WARNING', 'CRITICAL') NOT NULL,
  device_id BIGINT UNSIGNED NULL,
  message VARCHAR(500) NOT NULL,
  occurred_at DATETIME(3) NOT NULL,
  acknowledged_at DATETIME(3) NULL,
  record_origin ENUM('LIVE', 'DEMO') NOT NULL DEFAULT 'LIVE',
  PRIMARY KEY (id),
  KEY idx_alerts_time (occurred_at),
  KEY idx_alerts_type_time (alert_type, occurred_at),
  CONSTRAINT fk_alerts_device FOREIGN KEY (device_id)
    REFERENCES devices (id) ON DELETE SET NULL
) ENGINE=InnoDB;

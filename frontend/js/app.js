const $ = (selector) => document.querySelector(selector);
// Live Server utilise l'API du backend séparé ; l'application desktop est servie par Spring Boot.
const API = window.location.port === "5500" ? "http://127.0.0.1:8080/api" : "/api";
const HISTORY_LIMIT = 1_000;
const MAX_POINTS = 60;

const ICONS = {
  home: "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z",
  monitor: "M3 4h18v12H3zM8 20h8M12 16v4",
  activity: "M3 12h4l3-8 4 16 3-8h4",
  shield: "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z",
  clock: "M12 7v5l3 2M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z",
  bar: "M5 20V10M12 20V4M19 20v-7",
  sliders: "M4 7h9M17 7h3M4 17h3M11 17h9M15 4v6M9 14v6",
  bell: "M6 16V11a6 6 0 1 1 12 0v5l2 2H4zM10 21h4",
  search: "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM21 21l-5-5",
  wifi: "M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0M12 19.5h.01M2 9a14 14 0 0 1 20 0",
};

const NAVIGATION = [
  ["Réseau", [["dash", "Dashboard", "home"], ["dev", "Appareils", "monitor"], ["flow", "Débit réseau", "activity"], ["mon", "Surveillance", "shield"]]],
  ["Analyse", [["hist", "Historique", "clock"]]],
  ["Système", [["set", "Paramètres", "sliders"]]],
];

const DEVICE_TYPES = {
  COMPUTER: "Ordinateur", SMARTPHONE: "Smartphone", TABLET: "Tablette",
  TV: "Téléviseur", ROUTER: "Routeur", UNKNOWN: "Inconnu",
};
const STATUS_LABELS = ["Hors ligne", "En ligne", "Inconnu"];
const DEMO_PERIODS = {
  1: { total: 1.8 }, 6: { total: 9.6 },
  24: { total: 38.4 }, 168: { total: 214.5 }, 720: { total: 842.7 },
};

let devices = [];
let view = "dash";
let selectedDevice = 1;
let periodHours = 1;
let searchText = "";
let demoMode = true;
let databaseUp = false;
let networkStatus = null;
let trafficHistory = [];
let connectionHistory = [];
let consumptionSummary = null;
let latestTraffic = null;
let networkQuality = null;
let demoDownload = 24;
let demoUpload = 8;
let downloadPoints = [];
let uploadPoints = [];
let lastTrafficTimestamp = "";
let refreshing = false;
let summaryRequest = 0;
let backendAvailable = false;

function icon(name, size = 18) {
  return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${ICONS[name]}"/></svg>`;
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

function formatNumber(value, digits = 1) {
  return Number(value).toFixed(digits).replace(".", ",");
}

function formatTimestamp(value) {
  if (!value) return "n/d";
  const normalized = /(?:Z|[+-]\d\d:\d\d)$/.test(value) ? value : `${value}Z`;
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) return "n/d";
  const ageMs = Date.now() - date.getTime();
  if (ageMs >= 0 && ageMs < 120_000) return "à l’instant";
  return new Intl.DateTimeFormat("fr-FR", { dateStyle: "short", timeStyle: "short" }).format(date);
}

function renderNavigation() {
  $("#nav").innerHTML = NAVIGATION.map(([heading, items]) =>
    `<h3>${heading}</h3>${items.map(([key, label, iconName]) =>
      `<button data-k="${key}" ${key === view ? 'aria-current="page"' : ""}>${icon(iconName)}${label}</button>`
    ).join("")}`
  ).join("");
}

function showView() {
  document.querySelectorAll("[data-v]").forEach((element) => {
    const views = element.dataset.v.split(" ");
    element.hidden = !views.includes(view);
  });
  $(".low").style.gridTemplateColumns = view === "dev" ? "1fr" : "";
  renderNavigation();
}

function setNetworkSummary() {
  if (!networkStatus) {
    $("#netChip").textContent = demoMode ? "Mode DÉMO · aucun réseau réel détecté" : "Réseau local indisponible";
    return;
  }
  $("#netChip").textContent = `${networkStatus.interfaceName} · ${networkStatus.localIp}/${networkStatus.cidr.split("/")[1]} · passerelle ${networkStatus.gatewayIp}`;
  $("#sub").textContent = `${devices.filter((device) => device.s === 1).length} appareil(s) en ligne sur ${networkStatus.cidr}`;
}

function setDemoNotice() {
  const notice = $("#demoNotice");
  notice.hidden = !demoMode;
  if (!demoMode) return;
  const reason = backendAvailable ? "MySQL est indisponible" : "le backend local ne répond pas";
  notice.textContent = `MODE DÉMO — ${reason}. Aucun appareil fictif n'est placé sur le radar ou dans l'inventaire ; les valeurs de débit de démonstration sont simulées.`;
}

function setBackendBadge(backendUp, databaseAvailable, partialError = false) {
  const badge = $("#be");
  let text;
  let warning;
  if (!backendUp) {
    text = "DÉMO · backend déconnecté";
    warning = true;
  } else if (!databaseAvailable) {
    text = "Backend connecté · MySQL indisponible · DÉMO";
    warning = true;
  } else if (partialError) {
    text = "Backend connecté · erreur de lecture des données";
    warning = true;
  } else if (demoMode) {
    text = "Backend connecté · données réelles indisponibles";
    warning = true;
  } else {
    text = "Backend connecté · MySQL connecté";
    warning = false;
  }
  badge.innerHTML = `<i class="d0${warning ? " w" : ""}"></i>${text}`;
  badge.title = text;
}

function mapDevice(row) {
  const type = DEVICE_TYPES[row.deviceTypeEstimated] || "Inconnu";
  const lastSeen = formatTimestamp(row.lastSeenUtc);
  return {
    id: row.id,
    n: row.hostname || row.vendorEstimated || `Appareil ${row.ipAddress}`,
    ip: row.ipAddress || "n/d",
    mac: row.macAddress || "n/d",
    v: row.vendorEstimated || "Inconnu",
    t: type,
    s: row.online ? 1 : 0,
    lat: null,
    seen: lastSeen,
    first: formatTimestamp(row.firstSeenUtc),
    pc: false,
  };
}

function radarPosition(device) {
  const octet = Number(device.ip.split(".").at(-1)) || 1;
  const angle = (octet * 47) % 360;
  const radius = Number.isFinite(device.lat)
    ? 0.18 + Math.min(device.lat, 100) / 100 * 0.72
    : 0.68;
  const radians = angle * Math.PI / 180;
  return { angle, x: 50 + radius * 50 * Math.sin(radians), y: 50 - radius * 50 * Math.cos(radians) };
}

function renderRadar() {
  const radar = $("#radar");
  radar.querySelectorAll(".node").forEach((node) => node.remove());
  devices.forEach((device, index) => {
    if (device.t === "Routeur") return;
    const position = radarPosition(device);
    const node = document.createElement("button");
    node.className = `node${device.s === 0 ? " off" : device.s === 2 ? " unk" : ""}${index === selectedDevice ? " sel" : ""}`;
    node.setAttribute("aria-label", device.n);
    node.title = device.n;
    node.style.left = `${position.x}%`;
    node.style.top = `${position.y}%`;
    if (demoMode) node.style.animationDelay = `${(position.angle / 360 * 8).toFixed(2)}s`;
    else node.style.animation = "none";
    node.addEventListener("click", () => selectDevice(index));
    radar.appendChild(node);
  });
  const online = devices.filter((device) => device.s === 1).length;
  $("#cnt").textContent = `${online} sur ${devices.length} en ligne`;
  $("#k1").textContent = String(online);
  if (!networkStatus) $("#sub").textContent = `${online} appareil(s) affiché(s)${demoMode ? " en mode démo" : ""}`;
  $("#radarNote").textContent = demoMode
    ? "DÉMO · aucun appareil fictif affiché ; latence réelle non mesurée."
    : "Position illustrative ; la latence individuelle n’est pas mesurée.";
}

function renderDeviceDetails() {
  const device = devices[selectedDevice];
  if (!device) {
    $("#det").innerHTML = `<div class="w2">${demoMode ? "Aucun appareil réel affiché en mode DÉMO" : "Aucun appareil enregistré"}</div>`;
    return;
  }
  const escaped = {
    name: escapeHtml(device.n), ip: escapeHtml(device.ip), mac: escapeHtml(device.mac),
    vendor: escapeHtml(device.v), type: escapeHtml(device.t), seen: escapeHtml(device.seen),
    status: escapeHtml(STATUS_LABELS[device.s]),
  };
  $("#det").innerHTML = `<div class="w2">${escaped.name}</div>
    <div><span>Adresse IP</span>${escaped.ip}</div>
    <div><span>Adresse MAC</span>${escaped.mac}</div>
    <div><span>Fabricant</span>${escaped.vendor}${device.v !== "Inconnu" ? '<small class="est">estimé</small>' : ""}</div>
    <div><span>Type</span>${escaped.type}${device.t !== "Routeur" ? '<small class="est">estimé</small>' : ""}</div>
    <div><span>État</span>${escaped.status}</div>
    <div><span>Dernière détection</span>${escaped.seen}</div>`;
}

function renderDeviceTable() {
  const query = searchText.trim().toLocaleLowerCase("fr-FR");
  const rows = devices.map((device, index) => ({ device, index })).filter(({ device }) =>
    !query || [device.n, device.ip, device.mac, device.v, device.t].join(" ").toLocaleLowerCase("fr-FR").includes(query)
  );
  $("#tb").innerHTML = rows.map(({ device, index }) => {
    const status = STATUS_LABELS[device.s];
    const safe = [device.n, device.v, device.t, device.ip, device.mac, device.seen, status].map(escapeHtml);
    const typeNote = device.t === "Routeur" ? "" : `, ${safe[2].toLocaleLowerCase("fr-FR")} estimé`;
    return `<tr class="row${index === selectedDevice ? " sel" : ""}" data-i="${index}">
      <td>${safe[0]}<span class="est">${safe[1]}${typeNote}</span></td>
      <td>${safe[3]}</td><td>${safe[4]}</td>
      <td title="Disponible seulement si le routeur expose ces statistiques">n/d</td>
      <td>${safe[5]}</td><td><span class="pill p${device.s}">${safe[6]}</span></td>
    </tr>`;
  }).join("") || `<tr><td colspan="6" class="note">${demoMode ? "Mode DÉMO : aucun appareil réel n'est affiché." : "Aucun appareil enregistré."}</td></tr>`;
}

function selectDevice(index) {
  selectedDevice = index;
  renderRadar();
  renderDeviceDetails();
  renderDeviceTable();
}

function renderHeatmap() {
  const colors = ["#262628", "#4b2c1b", "#80411c", "#c75a1c", "#f97316"];
  if (!demoMode || devices.length === 0) {
    $("#heatNote").textContent = demoMode
      ? "DÉMO · aucune activité par appareil simulée"
      : "Aucune mesure horaire enregistrée";
    $("#heat").innerHTML = "";
    return;
  }
  $("#heatNote").textContent = "Données fictives · 24 dernières heures";
  let cells = "";
  devices.forEach((device, row) => {
    cells += `<b title="${escapeHtml(device.n)}">${escapeHtml(device.n)}</b>`;
    for (let hour = 0; hour < 24; hour += 1) {
      const activeWindow = hour >= 18 || (hour >= 6 && hour <= 8) ? 1 : hour < 5 ? 0.15 : 0.55;
      const noise = Math.abs(Math.sin(row * 12.99 + hour * 78.23) * 43_758.5) % 1;
      const level = device.s === 0 && hour > 10 ? 0 : Math.min(4, Math.floor(noise * activeWindow * 5.2));
      cells += `<i title="${hour} h · démo" style="background:${colors[level]}"></i>`;
    }
  });
  $("#heat").innerHTML = cells;
}

function renderAlerts(alerts) {
  if (!demoMode && alerts.length === 0) {
    $("#al").innerHTML = '<p class="note">Aucune alerte réelle enregistrée.</p>';
    $("#monitorAlerts").innerHTML = '<p class="note">Aucune alerte réelle enregistrée.</p>';
    return;
  }
  const rows = demoMode ? [
    { severity: "CRITICAL", message: "[DÉMO] Un appareil fictif a quitté le réseau.", occurredAtUtc: null },
    { severity: "WARNING", message: "[DÉMO] Nouvel appareil fictif détecté.", occurredAtUtc: null },
  ] : alerts;
  const content = rows.map((alert) => {
    const color = alert.severity === "CRITICAL" ? "bad" : alert.severity === "INFO" ? "ok" : "warn";
    const message = escapeHtml(alert.message);
    const when = escapeHtml(formatTimestamp(alert.occurredAtUtc));
    return `<div class="al"><i style="background:var(--${color})"></i><div>${message}<small>${when}</small></div></div>`;
  }).join("");
  $("#al").innerHTML = content;
  $("#monitorAlerts").innerHTML = content;
}

function renderMeasurementRows(target, rows) {
  const body = $(target);
  if (!rows.length) {
    body.innerHTML = '<tr><td colspan="5" class="note">Aucune mesure enregistrée.</td></tr>';
    return;
  }
  body.innerHTML = rows.slice(0, 100).map((row) => {
    const date = escapeHtml(formatTimestamp(row.measuredAtUtc));
    const received = formatNumber(Number(row.receivedBytes) / 1_000_000, 3);
    const sent = formatNumber(Number(row.sentBytes) / 1_000_000, 3);
    const source = row.measurementSource === "WINDOWS_COUNTER"
      ? "Compteurs Windows" : escapeHtml(row.measurementSource || "Inconnu");
    return `<tr><td>${date}</td><td>${received} Mo</td><td>${sent} Mo</td><td>${escapeHtml(row.intervalMs)} ms</td><td>${source}</td></tr>`;
  }).join("");
}

function renderMonitorView() {
  const online = devices.filter((device) => device.s === 1).length;
  $("#monitorNetwork").textContent = networkStatus?.status === "CONNECTED" ? "Connecté" : "Indisponible";
  $("#monitorOnline").textContent = String(online);
  $("#monitorOffline").textContent = String(Math.max(0, devices.length - online));
  const quality = networkQuality;
  const targets = [quality?.gateway, quality?.internet].filter(Boolean);
  $("#qualityRows").innerHTML = targets.length ? targets.map((target) => {
    const stateLabel = target.state === "MEASURED" ? "Mesuré"
      : target.state === "NO_RESPONSE" ? "Aucune réponse" : "Indisponible";
    const stateClass = target.state === "MEASURED" ? "p1" : target.state === "NO_RESPONSE" ? "p2" : "p0";
    const replies = target.probesSent > 0 ? target.probesReceived + "/" + target.probesSent : "n/d";
    const average = target.averageLatencyMs == null ? "n/d" : formatNumber(target.averageLatencyMs) + " ms";
    const minMax = target.minimumLatencyMs == null ? "n/d"
      : formatNumber(target.minimumLatencyMs) + " / " + formatNumber(target.maximumLatencyMs) + " ms";
    const loss = target.packetLossPercent == null ? "n/d" : formatNumber(target.packetLossPercent) + " %";
    return "<tr><td>" + escapeHtml(target.targetName) + "</td><td>" + escapeHtml(target.targetAddress || "n/d")
      + "</td><td><span class=\"pill " + stateClass + "\">" + stateLabel + "</span></td><td>" + replies
      + "</td><td>" + average + "</td><td>" + minMax + "</td><td>" + loss + "</td></tr>";
  }).join("") : '<tr><td colspan="7" class="note">Mesure ICMP en attente du démarrage du backend.</td></tr>';
  $("#qualityChecked").textContent = quality?.checkedAtUtc
    ? "Dernière sonde : " + formatTimestamp(quality.checkedAtUtc) : "En attente de mesure";
  const noReply = targets.filter((target) => target.state === "NO_RESPONSE");
  $("#qualityNote").textContent = noReply.length
    ? "Aucune réponse ICMP de " + noReply.map((target) => target.targetName).join(" et ")
      + ". Le filtrage ICMP est possible : cela ne prouve pas à lui seul une coupure. Mesure depuis ce PC, sans lecture du contenu des communications."
    : quality?.limitation || "Mesure du trajet aller-retour depuis ce PC. ICMP peut être filtré ; ces sondes ne lisent aucun contenu applicatif.";
  const body = $("#monitorDevices");
  body.innerHTML = devices.length ? devices.map((device) => {
    const state = device.s === 1 ? "En ligne" : device.s === 0 ? "Hors ligne" : "Inconnu";
    return `<tr><td>${escapeHtml(device.n)}</td><td>${escapeHtml(device.ip)}</td><td><span class="pill p${device.s}">${state}</span></td><td>${escapeHtml(device.seen || "n/d")}</td></tr>`;
  }).join("") : '<tr><td colspan="4" class="note">Aucun appareil enregistré.</td></tr>';
}

function renderHistoryView() {
  renderMeasurementRows("#trafficRows", trafficHistory);
  renderMeasurementRows("#historyTrafficRows", trafficHistory);
  const body = $("#connectionRows");
  if (!connectionHistory.length) {
    body.innerHTML = '<tr><td colspan="5" class="note">Aucun événement de connexion enregistré.</td></tr>';
    return;
  }
  body.innerHTML = connectionHistory.map((row) => {
    const name = row.hostname || `Appareil ${row.ipAddress}`;
    const closed = row.disconnectedAtUtc
      ? formatTimestamp(row.disconnectedAtUtc) : "Présent lors du dernier scan";
    return `<tr><td>${escapeHtml(name)}</td><td>${escapeHtml(row.ipAddress)}</td><td>${escapeHtml(row.detectedBy)}</td><td>${escapeHtml(formatTimestamp(row.connectedAtUtc))}</td><td>${escapeHtml(closed)}</td></tr>`;
  }).join("");
}

function renderSettingsView() {
  const rows = [
    ["Backend local", databaseUp ? "Connecté · MySQL UP" : demoMode ? "Mode DÉMO · service indisponible" : "MySQL indisponible"],
    ["Adresse d'écoute", "127.0.0.1:8080 — accès local uniquement"],
    ["Interface réseau", networkStatus?.interfaceName || "Non détectée"],
    ["Réseau surveillé", networkStatus?.cidr || "Non détecté"],
    ["Passerelle", networkStatus?.gatewayIp || "Non détectée"],
    ["Adresse publique", networkStatus?.publicIp || "Non relevée"],
    ["Découverte d'appareils", "Nmap · nmap -sn · environ toutes les 60 secondes"],
    ["Compteur de trafic", "Carte réseau de ce PC · Windows"],
    ["Sondes de qualité", String(networkQuality?.probeCount || 4) + " sondes ICMP vers passerelle et "
      + (networkQuality?.internet?.targetAddress || "1.1.1.1") + " environ toutes les "
      + String(networkQuality?.intervalSeconds || 60) + " s"],
    ["CORS frontend", "http://127.0.0.1:5500"],
  ];
  $("#settingsGrid").innerHTML = rows.map(([label, value]) =>
    `<dt>${escapeHtml(label)}</dt><dd>${escapeHtml(value)}</dd>`
  ).join("");
}

function pushPoint(download, upload) {
  downloadPoints.push(Math.max(0, Number(download) || 0));
  uploadPoints.push(Math.max(0, Number(upload) || 0));
  if (downloadPoints.length > MAX_POINTS) downloadPoints.shift();
  if (uploadPoints.length > MAX_POINTS) uploadPoints.shift();
}

function curve(values, max) {
  if (values.length < 2) return "";
  const points = values.map((value, index) => [index / (MAX_POINTS - 1) * 600, 190 - Math.min(value, max) / max * 160 - 10]);
  let path = `M${points[0].join(" ")}`;
  for (let index = 1; index < points.length; index += 1) {
    const previous = points[index - 1];
    const current = points[index];
    const middle = (previous[0] + current[0]) / 2;
    path += `C${middle} ${previous[1]} ${middle} ${current[1]} ${current[0]} ${current[1]}`;
  }
  return path;
}

function currentMetrics() {
  if (demoMode) return { download: demoDownload, upload: demoUpload };
  if (!latestTraffic?.available || !latestTraffic.measurement) return null;
  return {
    download: latestTraffic.measurement.downloadMbps,
    upload: latestTraffic.measurement.uploadMbps,
  };
}

function renderChart() {
  const metrics = currentMetrics();
  const sampleValues = [...downloadPoints, ...uploadPoints,
    ...(metrics ? [metrics.download, metrics.upload] : [])];
  const observedPeak = sampleValues.length ? Math.max(...sampleValues) : 0;
  const chartMax = observedPeak > 0 ? Math.max(0.2, Math.ceil(observedPeak * 1.2 * 10) / 10) : 1;
  const downloadPath = curve(downloadPoints, chartMax);
  const uploadPath = curve(uploadPoints, chartMax);
  const grid = [50, 100, 150].map((y) =>
    `<line x1="0" x2="600" y1="${y}" y2="${y}" stroke="#2b2b2e" stroke-dasharray="3 5"/>`
  ).join("");
  const lines = downloadPath
    ? `<path d="${downloadPath}L600 190L0 190Z" fill="url(#g)"/><path d="${downloadPath}" fill="none" stroke="#f97316" stroke-width="2.4" vector-effect="non-scaling-stroke"/><path d="${uploadPath}" fill="none" stroke="#ffb27a" stroke-width="1.6" stroke-dasharray="5 4" vector-effect="non-scaling-stroke"/>`
    : '<text x="300" y="100" fill="#8d8d93" text-anchor="middle">En attente de mesures</text>';
  const chartMarkup = (gradientId) => {
    const chartLines = lines.replaceAll("url(#g)", `url(#${gradientId})`);
    return `<defs><linearGradient id="${gradientId}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#f97316" stop-opacity=".35"/><stop offset="1" stop-color="#f97316" stop-opacity="0"/></linearGradient></defs>${grid}${chartLines}`;
  };
  $("#chart").innerHTML = chartMarkup("gradient-overview");
  $("#chartFlow").innerHTML = chartMarkup("gradient-flow");

  $("#dl").textContent = metrics ? formatNumber(metrics.download) : "n/d";
  $("#ul").textContent = metrics ? formatNumber(metrics.upload) : "n/d";
  $("#rate").textContent = metrics ? `${demoMode ? "DÉMO · " : ""}${formatNumber(metrics.download)} Mbps` : "n/d";
  $("#flowDl").textContent = metrics ? formatNumber(metrics.download) : "n/d";
  $("#flowUl").textContent = metrics ? formatNumber(metrics.upload) : "n/d";
  const measurement = latestTraffic?.measurement;
  $("#flowInterval").textContent = measurement ? String(measurement.intervalMs) : "n/d";
  $("#flowSource").textContent = measurement?.measurementSource === "WINDOWS_COUNTER"
    ? "Compteurs Windows" : demoMode ? "DÉMO" : "n/d";
  $("#flowMeasuredAt").textContent = measurement
    ? `Mesuré ${formatTimestamp(measurement.measuredAtUtc)}` : "En attente d'une mesure";
  const internetQuality = networkQuality?.internet;
  $("#lat").textContent = internetQuality?.averageLatencyMs == null
    ? "n/d" : formatNumber(internetQuality.averageLatencyMs);
  $("#latUnit").textContent = internetQuality?.averageLatencyMs == null ? "" : "ms";
  $("#loss").textContent = internetQuality?.packetLossPercent == null
    ? "n/d" : formatNumber(internetQuality.packetLossPercent);
  $("#lossUnit").textContent = internetQuality?.packetLossPercent == null ? "" : "%";
  $("#peak").textContent = demoMode
    ? `DÉMO · pic récent : ${formatNumber(observedPeak)} Mbps`
    : observedPeak > 0 ? `Pic récent : ${formatNumber(observedPeak)} Mbps` : "En attente de mesure";
  const pcTrafficCell = $("#pcr");
  if (pcTrafficCell) pcTrafficCell.textContent = metrics
    ? `↓ ${formatNumber(metrics.download)} · ↑ ${formatNumber(metrics.upload)} Mbps`
    : "n/d";
}

function renderConsumption() {
  if (demoMode) {
    $("#k2").textContent = `DÉMO · ${formatNumber(DEMO_PERIODS[periodHours].total)}`;
    $("#k2Unit").textContent = "Go";
    return;
  }
  if (!consumptionSummary || consumptionSummary.measurementCount === 0) {
    $("#k2").textContent = "n/d";
    $("#k2Unit").textContent = "";
    return;
  }
  const bytes = Number(consumptionSummary.receivedBytes) + Number(consumptionSummary.sentBytes);
  if (bytes < 1_000_000) {
    $("#k2").textContent = formatNumber(bytes / 1_000, 1);
    $("#k2Unit").textContent = "Ko";
  } else if (bytes < 1_000_000_000) {
    $("#k2").textContent = formatNumber(bytes / 1_000_000, 1);
    $("#k2Unit").textContent = "Mo";
  } else {
    $("#k2").textContent = formatNumber(bytes / 1_000_000_000, 2);
    $("#k2Unit").textContent = "Go";
  }
}

async function refreshTrafficSummary() {
  if (demoMode || !databaseUp) {
    consumptionSummary = null;
    renderConsumption();
    return;
  }
  const requestId = ++summaryRequest;
  const requestedPeriod = periodHours;
  try {
    const result = await requestJson(`/traffic/summary?hours=${requestedPeriod}`);
    if (requestId !== summaryRequest || requestedPeriod !== periodHours) return;
    consumptionSummary = result;
  } catch {
    if (requestId === summaryRequest) consumptionSummary = null;
  }
  renderConsumption();
}

function renderPeriod() {
  document.querySelectorAll("#seg button").forEach((button) =>
    button.setAttribute("aria-pressed", String(Number(button.dataset.p) === periodHours))
  );
  renderConsumption();
  renderChart();
}

async function requestJson(path, timeoutMs = 3_000) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(`${API}${path}`, { signal: controller.signal, cache: "no-store" });
    if (!response.ok) throw new Error(`API ${response.status}`);
    return await response.json();
  } finally {
    clearTimeout(timeout);
  }
}

async function refreshBackendState() {
  if (refreshing) return;
  refreshing = true;
  let backendUp = false;
  let health = null;
  try {
    health = await requestJson("/health");
    backendUp = health.backend === "UP";
  } catch {
    // Le tableau de bord garde son mode démo si le serveur ne répond pas.
  }

  backendAvailable = backendUp;
  databaseUp = health?.database === "UP";
  const nextDemoMode = !backendUp || !databaseUp;
  if (nextDemoMode !== demoMode) {
    downloadPoints = [];
    uploadPoints = [];
    lastTrafficTimestamp = "";
  }
  demoMode = nextDemoMode;
  networkStatus = null;
  networkQuality = null;
  let qualityRequestResult = null;
  if (backendUp) {
    const [statusResult, qualityResult] = await Promise.allSettled([
      requestJson("/network/status"),
      requestJson("/network/quality"),
    ]);
    if (statusResult.status === "fulfilled") networkStatus = statusResult.value;
    qualityRequestResult = qualityResult;
    if (qualityResult.status === "fulfilled") networkQuality = qualityResult.value;
  }

  if (backendUp && databaseUp) {
    const [deviceResult, trafficResult, historyResult, alertResult, connectionResult, summaryResult] = await Promise.allSettled([
      requestJson("/devices"),
      requestJson("/traffic/live"),
      requestJson(`/traffic/history?limit=${HISTORY_LIMIT}`),
      requestJson("/alerts"),
      requestJson("/connections?limit=100"),
      requestJson(`/traffic/summary?hours=${periodHours}`),
    ]);
    devices = deviceResult.status === "fulfilled" ? deviceResult.value.map(mapDevice) : [];
    latestTraffic = trafficResult.status === "fulfilled" ? trafficResult.value : null;
    trafficHistory = historyResult.status === "fulfilled" ? historyResult.value : [];
    connectionHistory = connectionResult.status === "fulfilled" ? connectionResult.value : [];
    consumptionSummary = summaryResult.status === "fulfilled" ? summaryResult.value : null;
    const alerts = alertResult.status === "fulfilled" ? alertResult.value : [];
    renderAlerts(alerts);
    const partialError = [deviceResult, trafficResult, historyResult, alertResult, connectionResult, summaryResult,
      qualityRequestResult].some((result) => result?.status === "rejected");
    setBackendBadge(backendUp, databaseUp, partialError);
  } else {
    devices = [];
    latestTraffic = null;
    trafficHistory = [];
    connectionHistory = [];
    consumptionSummary = null;
    renderAlerts([]);
    setBackendBadge(backendUp, databaseUp);
  }

  setNetworkSummary();
  setDemoNotice();
  selectedDevice = devices.length ? Math.min(selectedDevice, devices.length - 1) : 0;
  renderRadar();
  renderChart();
  renderDeviceDetails();
  renderDeviceTable();
  renderHeatmap();
  renderPeriod();
  renderMonitorView();
  renderHistoryView();
  renderSettingsView();
  refreshing = false;
}

async function refreshTraffic() {
  if (demoMode) {
    demoDownload = Math.max(3, Math.min(60, demoDownload + (Math.random() - 0.5) * 7));
    demoUpload = Math.max(0.5, Math.min(18, demoUpload + (Math.random() - 0.5) * 3));
    pushPoint(demoDownload, demoUpload);
    renderChart();
    return;
  }
  if (!databaseUp) return;
  try {
    const traffic = await requestJson("/traffic/live", 2_500);
    latestTraffic = traffic;
    const measurement = traffic?.measurement;
    if (traffic?.available && measurement && measurement.measuredAtUtc !== lastTrafficTimestamp) {
      lastTrafficTimestamp = measurement.measuredAtUtc;
      pushPoint(measurement.downloadMbps, measurement.uploadMbps);
    }
    renderChart();
  } catch {
    // Les valeurs restent n/d si l'API de trafic ne répond pas.
  }
}

$("#logo").innerHTML = icon("wifi", 22);
$("#hub").innerHTML = icon("wifi", 22);
$("#gear").innerHTML = icon("sliders");
$("#sicon").innerHTML = icon("search", 16);
$("#bell").innerHTML = icon("bell");
document.querySelectorAll("[data-i]").forEach((element) => { element.innerHTML = icon(element.dataset.i); });
$("#hello").textContent = new Date().getHours() < 18 ? "Bonjour" : "Bonsoir";

$("#nav").addEventListener("click", (event) => {
  const button = event.target.closest("button[data-k]");
  if (button) { view = button.dataset.k; showView(); }
});
$("#seg").addEventListener("click", (event) => {
  const button = event.target.closest("button[data-p]");
  if (button) { periodHours = Number(button.dataset.p); renderPeriod(); refreshTrafficSummary(); }
});
$("#tb").addEventListener("click", (event) => {
  const row = event.target.closest("tr[data-i]");
  if (row) selectDevice(Number(row.dataset.i));
});
$("#q").addEventListener("input", (event) => {
  searchText = event.target.value;
  renderDeviceTable();
});

renderNavigation();
renderPeriod();
showView();
setDemoNotice();
refreshBackendState();
setInterval(refreshBackendState, 10_000);
setInterval(refreshTraffic, 1_000);

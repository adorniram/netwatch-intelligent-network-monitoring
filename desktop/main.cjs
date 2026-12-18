const { app, BrowserWindow, dialog } = require("electron");
const { spawn } = require("node:child_process");
const fs = require("node:fs");
const path = require("node:path");
const { pathToFileURL } = require("node:url");

const HOST = "127.0.0.1";
const PORT = 8080;
const APP_URL = "http://" + HOST + ":" + PORT + "/";
const APP_ORIGIN = new URL(APP_URL).origin;
const STARTUP_TIMEOUT_MS = 30_000;

let backendProcess = null;
let backendLog = null;
let mainWindow = null;
let startupError = null;
let backendExitCode = null;

app.setName("NETWATCH");
app.setPath("userData", path.join(app.getPath("appData"), "NETWATCH"));

const hasSingleInstance = app.requestSingleInstanceLock();
if (!hasSingleInstance) {
  app.quit();
} else {
  app.on("second-instance", () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.focus();
    }
  });

  app.whenReady().then(startApplication).catch(showStartupError);
  app.on("window-all-closed", () => app.quit());
  app.on("before-quit", stopBackend);
}

async function startApplication() {
  const existingHealth = await getBackendHealth();
  if (existingHealth) {
    throw new Error("Le port local 8080 est déjà utilisé. Ferme l'ancien backend NETWATCH, puis relance l'application.");
  }

  const jarPath = getBackendJarPath();
  if (!fs.existsSync(jarPath)) {
    throw new Error("Le backend NETWATCH est absent. Reconstruis l'application avec la commande npm run desktop:make.");
  }

  const configPath = prepareLocalConfiguration();
  const logDirectory = path.join(app.getPath("userData"), "logs");
  fs.mkdirSync(logDirectory, { recursive: true });
  backendLog = fs.createWriteStream(path.join(logDirectory, "backend.log"), { flags: "a" });
  backendLog.on("error", () => { });

  const javaExecutable = process.env.NETWATCH_JAVA || "java";
  const javaArguments = ["-jar", jarPath];
  if (fs.existsSync(configPath)) {
    javaArguments.push("--spring.config.additional-location=" + pathToFileURL(configPath).href);
  }

  backendProcess = spawn(javaExecutable, javaArguments, {
    cwd: app.getPath("userData"),
    windowsHide: true,
    stdio: ["ignore", "pipe", "pipe"],
  });
  backendProcess.stdout.pipe(backendLog, { end: false });
  backendProcess.stderr.pipe(backendLog, { end: false });
  backendProcess.on("error", (error) => {
    startupError = error;
    backendLog.write("Échec de lancement du backend : " + error.message + "\n");
  });
  backendProcess.on("exit", (code) => { backendExitCode = code; });

  await waitForBackend();
  createMainWindow();
}

function getBackendJarPath() {
  return app.isPackaged
    ? path.join(process.resourcesPath, "netwatch-backend-0.1.0.jar")
    : path.resolve(__dirname, "../backend/target/netwatch-backend-0.1.0.jar");
}

function prepareLocalConfiguration() {
  const userConfig = path.join(app.getPath("userData"), "application-local.properties");
  if (fs.existsSync(userConfig) || app.isPackaged) return userConfig;

  // Migration locale : copie l'ancien fichier ignoré par Git sans afficher son contenu.
  const projectConfig = path.resolve(__dirname, "../backend/src/main/resources/application-local.properties");
  if (fs.existsSync(projectConfig)) {
    fs.mkdirSync(path.dirname(userConfig), { recursive: true });
    fs.copyFileSync(projectConfig, userConfig);
  }
  return userConfig;
}

async function getBackendHealth() {
  try {
    const response = await fetch(APP_URL + "api/health", { signal: AbortSignal.timeout(1_000) });
    if (!response.ok) return null;
    const health = await response.json();
    return health.backend === "UP" ? health : null;
  } catch {
    return null;
  }
}

async function waitForBackend() {
  const deadline = Date.now() + STARTUP_TIMEOUT_MS;
  while (Date.now() < deadline) {
    if (startupError) throw new Error("Java n'a pas pu démarrer le backend. Vérifie Java 21 et sa présence dans PATH.");
    if (backendExitCode !== null) {
      throw new Error("Le backend s'est arrêté avant de répondre. Consulte le journal local NETWATCH.");
    }
    const health = await getBackendHealth();
    if (health) return health;
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  throw new Error("Le backend n'a pas répondu en 30 secondes. Vérifie Java, MySQL et le journal local NETWATCH.");
}

function createMainWindow() {
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 900,
    minWidth: 900,
    minHeight: 650,
    show: false,
    autoHideMenuBar: true,
    backgroundColor: "#0f0f10",
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  });

  mainWindow.webContents.setWindowOpenHandler(() => ({ action: "deny" }));
  mainWindow.webContents.on("will-navigate", (event, destination) => {
    try {
      if (new URL(destination).origin !== APP_ORIGIN) event.preventDefault();
    } catch {
      event.preventDefault();
    }
  });
  mainWindow.once("ready-to-show", () => mainWindow.show());
  mainWindow.on("closed", () => { mainWindow = null; });
  mainWindow.loadURL(APP_URL).catch((error) => showStartupError(error));
}

function showStartupError(error) {
  const logPath = path.join(app.getPath("userData"), "logs", "backend.log");
  dialog.showErrorBox(
    "NETWATCH n'a pas pu démarrer",
    String(error.message || error) + "\n\nJournal local : " + logPath,
  );
  app.quit();
}

function stopBackend() {
  if (backendProcess && backendProcess.exitCode === null) backendProcess.kill();
  if (backendLog) backendLog.end();
}

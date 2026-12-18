$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$electronDirectory = Join-Path $projectRoot "node_modules\electron\dist\"
$backendJar = Join-Path $projectRoot "backend\target\netwatch-backend-0.1.0.jar"
$applicationDirectory = Join-Path $projectRoot "out\NETWATCH"
$resourcesDirectory = Join-Path $applicationDirectory "resources"
$packagedAppDirectory = Join-Path $resourcesDirectory "app"

if (-not (Test-Path -LiteralPath (Join-Path $electronDirectory "electron.exe"))) {
    throw "Electron n'est pas installé. Exécute npm install depuis la racine du projet."
}
if (-not (Test-Path -LiteralPath $backendJar)) {
    throw "Le backend est absent. Exécute d'abord npm run desktop:make."
}

New-Item -ItemType Directory -Path $applicationDirectory -Force | Out-Null
Copy-Item -Path (Join-Path $electronDirectory "*") -Destination $applicationDirectory -Recurse -Force

$electronExecutable = Join-Path $applicationDirectory "electron.exe"
$netwatchExecutable = Join-Path $applicationDirectory "NETWATCH.exe"
if (Test-Path -LiteralPath $electronExecutable) {
    Move-Item -LiteralPath $electronExecutable -Destination $netwatchExecutable -Force
}

New-Item -ItemType Directory -Path $packagedAppDirectory -Force | Out-Null
New-Item -ItemType Directory -Path $resourcesDirectory -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $packagedAppDirectory "desktop") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $packagedAppDirectory "frontend") -Force | Out-Null
Copy-Item -Path (Join-Path $projectRoot "desktop\*") -Destination (Join-Path $packagedAppDirectory "desktop") -Recurse -Force
Copy-Item -Path (Join-Path $projectRoot "frontend\*") -Destination (Join-Path $packagedAppDirectory "frontend") -Recurse -Force
Copy-Item -LiteralPath (Join-Path $projectRoot "package.json") -Destination (Join-Path $packagedAppDirectory "package.json") -Force
Copy-Item -LiteralPath $backendJar -Destination (Join-Path $resourcesDirectory "netwatch-backend-0.1.0.jar") -Force

$instructions = @"
NETWATCH — application desktop Windows x64

Lance NETWATCH.exe pour ouvrir l'application.
Java 21 et le service MySQL 8.4 doivent être installés sur ce PC.
La configuration SQL et les journaux sont conservés dans %APPDATA%\NETWATCH.

Pour installer un raccourci sur le Bureau et dans le menu Démarrer :
  npm run desktop:install

Pour désinstaller les fichiers de l'application :
  npm run desktop:uninstall
"@
Set-Content -LiteralPath (Join-Path $applicationDirectory "LIRE-MOI.txt") -Value $instructions -Encoding utf8

Write-Host "Application desktop créée : $netwatchExecutable"
Write-Host "Ressources locales incluses ; les secrets MySQL ne sont pas empaquetés."

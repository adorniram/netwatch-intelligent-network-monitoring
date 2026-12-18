param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("start", "make")]
    [string]$Action
)

$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if (-not $maven) {
    $knownMaven = Join-Path $env:LOCALAPPDATA "Programs\Apache\apache-maven-3.10.3\bin\mvn.cmd"
    if (Test-Path -LiteralPath $knownMaven) {
        $mavenPath = $knownMaven
    } else {
        throw "Maven est introuvable. Installe-le ou ajoute mvn.cmd au PATH, puis recommence."
    }
} else {
    $mavenPath = $maven.Source
}

Push-Location $projectRoot
try {
    Write-Host "Construction du backend et de l'interface intégrée..."
    & $mavenPath -f (Join-Path $projectRoot "backend\pom.xml") -Pdesktop clean package "-Dmaven.test.skip=true"
    if ($LASTEXITCODE -ne 0) {
        throw "La construction Maven a échoué (code $LASTEXITCODE)."
    }

    # L'ancien secret local est copié dans AppData, jamais dans l'archive de l'application.
    $sourceConfig = Join-Path $projectRoot "backend\src\main\resources\application-local.properties"
    $dataDirectory = Join-Path $env:APPDATA "NETWATCH"
    $userConfig = Join-Path $dataDirectory "application-local.properties"
    if (-not (Test-Path -LiteralPath $userConfig) -and (Test-Path -LiteralPath $sourceConfig)) {
        New-Item -ItemType Directory -Path $dataDirectory -Force | Out-Null
        Copy-Item -LiteralPath $sourceConfig -Destination $userConfig
    }

    $npmScript = if ($Action -eq "start") { "electron:run" } else { "electron:make" }
    Write-Host "Lancement de la commande desktop : $npmScript"
    # VS Code peut injecter cette variable, qui force Electron à s'exécuter comme Node sans fenêtre.
    Remove-Item Env:ELECTRON_RUN_AS_NODE -ErrorAction SilentlyContinue
    $npm = Get-Command npm.cmd -ErrorAction Stop
    & $npm.Source run $npmScript
    if ($LASTEXITCODE -ne 0) {
        throw "La commande desktop a échoué (code $LASTEXITCODE)."
    }
} finally {
    Pop-Location
}

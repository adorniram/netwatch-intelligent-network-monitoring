$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$sourceDirectory = Join-Path $projectRoot "out\NETWATCH"
$sourceExecutable = Join-Path $sourceDirectory "NETWATCH.exe"
if (-not (Test-Path -LiteralPath $sourceExecutable)) {
    throw "L'application n'est pas encore construite. Exécute npm run desktop:make d'abord."
}

$installDirectory = Join-Path $env:LOCALAPPDATA "Programs\NETWATCH"
New-Item -ItemType Directory -Path $installDirectory -Force | Out-Null
Copy-Item -Path (Join-Path $sourceDirectory "*") -Destination $installDirectory -Recurse -Force

$desktopDirectory = [Environment]::GetFolderPath("DesktopDirectory")
$startMenuDirectory = Join-Path $env:APPDATA "Microsoft\Windows\Start Menu\Programs\NETWATCH"
New-Item -ItemType Directory -Path $startMenuDirectory -Force | Out-Null
$shell = New-Object -ComObject WScript.Shell
foreach ($shortcutPath in @(
    (Join-Path $desktopDirectory "NETWATCH.lnk"),
    (Join-Path $startMenuDirectory "NETWATCH.lnk")
)) {
    $shortcut = $shell.CreateShortcut($shortcutPath)
    $shortcut.TargetPath = Join-Path $installDirectory "NETWATCH.exe"
    $shortcut.WorkingDirectory = $installDirectory
    $shortcut.Description = "Supervision locale du réseau NETWATCH"
    $shortcut.IconLocation = Join-Path $installDirectory "NETWATCH.exe"
    $shortcut.Save()
}

Write-Host "NETWATCH est installé dans le profil Windows de cet utilisateur."
Write-Host "Les raccourcis du Bureau et du menu Démarrer sont prêts."

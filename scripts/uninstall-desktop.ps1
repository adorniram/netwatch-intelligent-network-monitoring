$ErrorActionPreference = "Stop"
$installDirectory = Join-Path $env:LOCALAPPDATA "Programs\NETWATCH"
$expectedDirectory = [IO.Path]::GetFullPath($installDirectory)
$programsDirectory = [IO.Path]::GetFullPath((Join-Path $env:LOCALAPPDATA "Programs"))
$resolvedDirectory = Resolve-Path -LiteralPath $installDirectory -ErrorAction SilentlyContinue

if ($resolvedDirectory) {
    $actualDirectory = [IO.Path]::GetFullPath($resolvedDirectory.Path)
    $allowedPrefix = $programsDirectory.TrimEnd('\') + '\'
    if ($actualDirectory -ne $expectedDirectory -or -not $actualDirectory.StartsWith($allowedPrefix, [StringComparison]::OrdinalIgnoreCase)) {
        throw "Le chemin d'installation résolu ne correspond pas au dossier NETWATCH attendu ; suppression annulée."
    }
    Remove-Item -LiteralPath $actualDirectory -Recurse -Force
}

$desktopShortcut = Join-Path ([Environment]::GetFolderPath("DesktopDirectory")) "NETWATCH.lnk"
$startMenuDirectory = Join-Path $env:APPDATA "Microsoft\Windows\Start Menu\Programs\NETWATCH"
Remove-Item -LiteralPath $desktopShortcut -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath (Join-Path $startMenuDirectory "NETWATCH.lnk") -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath $startMenuDirectory -Force -ErrorAction SilentlyContinue

Write-Host "Les fichiers installés et les raccourcis NETWATCH ont été supprimés."
Write-Host "La configuration MySQL et les journaux dans AppData ont été conservés."

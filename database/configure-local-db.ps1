$ErrorActionPreference = 'Stop'

$mysql = 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
$projectRoot = Split-Path -Parent $PSScriptRoot
$propertiesPath = Join-Path $projectRoot 'backend\src\main\resources\application-local.properties'

if (-not (Test-Path -LiteralPath $mysql)) {
    throw "Client MySQL introuvable : $mysql"
}

# MySQL demande root dans le terminal. Le nouveau mot de passe applicatif
# reste capturé en mémoire et n'est jamais imprimé par ce script.
$sql = "ALTER USER 'netwatch_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD; GRANT SELECT ON netwatch.* TO 'netwatch_app'@'localhost';"
$mysqlOutput = @(& $mysql --user=root --password --batch --raw --skip-column-names --execute=$sql 2>&1)
$mysqlExitCode = $LASTEXITCODE

if ($mysqlExitCode -ne 0) {
    throw 'MySQL n’a pas pu modifier le compte local. Vérifie le mot de passe root et que netwatch_app@localhost existe.'
}

$resultText = $mysqlOutput -join "`n"
$match = [regex]::Match($resultText, '(?m)^netwatch_app\tlocalhost\t([^\t\r\n]+)\t1\s*$')
if (-not $match.Success) {
    throw 'MySQL a réussi la commande, mais le mot de passe généré n’a pas été reconnu. Aucun fichier local n’a été modifié.'
}

$password = $match.Groups[1].Value.Replace('\', '\\')
$properties = @()
if (Test-Path -LiteralPath $propertiesPath) {
    $properties = [System.IO.File]::ReadAllLines($propertiesPath)
}

$usernameFound = $false
$passwordFound = $false
for ($index = 0; $index -lt $properties.Count; $index++) {
    if ($properties[$index] -match '^\s*spring\.datasource\.username=') {
        $properties[$index] = 'spring.datasource.username=netwatch_app'
        $usernameFound = $true
    } elseif ($properties[$index] -match '^\s*spring\.datasource\.password=') {
        $properties[$index] = "spring.datasource.password=$password"
        $passwordFound = $true
    }
}
if (-not $usernameFound) { $properties += 'spring.datasource.username=netwatch_app' }
if (-not $passwordFound) { $properties += "spring.datasource.password=$password" }

[System.IO.File]::WriteAllLines($propertiesPath, $properties, [System.Text.UTF8Encoding]::new($false))
Write-Output 'Compte MySQL local reconfiguré. Mot de passe renouvelé et enregistré dans le fichier local ignoré par Git.'

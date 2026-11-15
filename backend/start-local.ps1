# Run from any directory: powershell -File .\start-local.ps1
$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    throw 'Missing backend/.env. Create it with your local database settings.'
}
foreach ($line in Get-Content -LiteralPath $envFile) {
    $entry = $line.Trim()
    if (-not $entry -or $entry.StartsWith('#')) { continue }
    if ($entry -notmatch '^([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
        throw 'Invalid .env entry. Use NAME=value, one variable per line.'
    }
    $name = $Matches[1]
    $value = $Matches[2].Trim()
    if ($value.Length -ge 2) {
        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or
            ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
    }
    # Values are literal: no expression evaluation or variable interpolation.
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    throw 'Set JAVA_HOME in backend/.env to your JDK 25 directory (without /bin).'
}
$env:Path = "$(Join-Path $env:JAVA_HOME 'bin');$env:Path"
Push-Location $PSScriptRoot
try {
    & (Join-Path $PSScriptRoot 'mvnw.cmd') 'spring-boot:run'
    $runExitCode = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $runExitCode

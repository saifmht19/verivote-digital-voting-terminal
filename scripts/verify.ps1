param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force build | Out-Null
    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java src/generator/Build.java tests/Verify.java
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
    & java "-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory" -cp "build;$jarPath" Verify
    if ($LASTEXITCODE -ne 0) { throw 'Circuit verification failed' }
} finally { Pop-Location }

param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force build | Out-Null
    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java src/generator/BuildPhase2.java
    if ($LASTEXITCODE -ne 0) { throw 'Phase 2 compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" BuildPhase2
    if ($LASTEXITCODE -ne 0) { throw 'Phase 2 circuit generation failed' }
} finally { Pop-Location }

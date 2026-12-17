param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force build | Out-Null
    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java tests/VerifyPhase3.java
    if ($LASTEXITCODE -ne 0) { throw 'Phase 3 verification compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase3 @args
    if ($LASTEXITCODE -ne 0) { throw 'Phase 3 circuit verification failed' }
} finally { Pop-Location }

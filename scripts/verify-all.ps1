param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force build | Out-Null

    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java src/generator/Build.java tests/Verify.java
    if ($LASTEXITCODE -ne 0) { throw 'Phase 1 compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" Verify
    if ($LASTEXITCODE -ne 0) { throw 'Phase 1 verification failed' }

    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java tests/VerifyPhase2.java
    if ($LASTEXITCODE -ne 0) { throw 'Phase 2 verification compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase2
    if ($LASTEXITCODE -ne 0) { throw 'Phase 2 verification failed' }

    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase2 circuits/phase3/verivote.circ
    if ($LASTEXITCODE -ne 0) { throw 'Phase 2 regression on Phase 3 circuit failed' }

    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java tests/VerifyPhase3.java
    if ($LASTEXITCODE -ne 0) { throw 'Phase 3 verification compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase3
    if ($LASTEXITCODE -ne 0) { throw 'Phase 3 verification failed' }

    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" VerifyPhase3 circuits/final/verivote.circ
    if ($LASTEXITCODE -ne 0) { throw 'Final circuit verification failed' }

    $phase3Hash = (Get-FileHash circuits/phase3/verivote.circ -Algorithm SHA256).Hash
    $finalHash = (Get-FileHash circuits/final/verivote.circ -Algorithm SHA256).Hash
    if ($phase3Hash -ne $finalHash) { throw 'circuits/final/verivote.circ does not match circuits/phase3/verivote.circ' }
    Write-Host 'PASS: all VeriVote suites (Phase 1, Phase 2, Phase 2 regression on Phase 3, Phase 3/4, final copy).'
} finally { Pop-Location }

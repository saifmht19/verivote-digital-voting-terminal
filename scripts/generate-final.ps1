param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference='Stop'
$jarPath=(Resolve-Path -LiteralPath $LogisimJar).Path
Push-Location (Join-Path $PSScriptRoot '..')
try {
    & javac -cp $jarPath -d build tests/support/InMemoryPreferencesFactory.java src/generator/BuildPhase3.java
    if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
    & java '-Djava.util.prefs.PreferencesFactory=verivote.test.InMemoryPreferencesFactory' -cp "build;$jarPath" BuildPhase3 circuits/final/verivote.circ --panel
    if ($LASTEXITCODE -ne 0) { throw 'Generation failed' }
} finally { Pop-Location }

param([Parameter(Mandatory=$true)][string]$LogisimJar)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
$circuitPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../circuits/phase1/verivote.circ')).Path
& java -jar $jarPath $circuitPath
if ($LASTEXITCODE -ne 0) { throw "Logisim exited with code $LASTEXITCODE" }

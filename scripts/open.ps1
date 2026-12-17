param([Parameter(Mandatory=$true)][string]$LogisimJar, [ValidateSet('1','2','3','Final')][string]$Phase = 'Final')
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
$relativeCircuit = if ($Phase -eq 'Final') { 'circuits/final/verivote.circ' } else { "circuits/phase$Phase/verivote.circ" }
$circuitPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..\$relativeCircuit")).Path
& java -jar $jarPath $circuitPath
if ($LASTEXITCODE -ne 0) { throw "Logisim exited with code $LASTEXITCODE" }

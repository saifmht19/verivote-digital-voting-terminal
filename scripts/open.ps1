param([Parameter(Mandatory=$true)][string]$LogisimJar, [ValidateSet(1,2)][int]$Phase = 2)
$ErrorActionPreference = 'Stop'
$jarPath = (Resolve-Path -LiteralPath $LogisimJar).Path
$circuitPath = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "../circuits/phase$Phase/verivote.circ")).Path
& java -jar $jarPath $circuitPath
if ($LASTEXITCODE -ne 0) { throw "Logisim exited with code $LASTEXITCODE" }

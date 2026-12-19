[CmdletBinding()]
param(
    [string]$AndroidJar,
    [string]$BuildToolsDir
)

$ErrorActionPreference='Stop'
$gradle = if ($env:GRADLE_HOME) { Join-Path $env:GRADLE_HOME 'bin/gradle.bat' }
          else { (Get-Command gradle.bat -ErrorAction Stop).Source }
$options = @()
if ($AndroidJar) { $options += "-PandroidJar=$AndroidJar" }
if ($BuildToolsDir) { $options += "-PbuildToolsDir=$BuildToolsDir" }
Push-Location -LiteralPath $PSScriptRoot
try {
    & $gradle --offline --no-daemon assembleDebug @options
    $result=$LASTEXITCODE
} finally {
    Pop-Location
}
exit $result

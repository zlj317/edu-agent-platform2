# Unified Maven project: filesystem migration (ASCII only for PowerShell 5 parsing)
$ErrorActionPreference = 'Stop'
$root = 'D:\yudaoxm\AI\agent\edu-agent-platform2'
Set-Location $root
$domains = @('system','agent','knowledge','chat','govern','teaching')

foreach ($d in $domains) {
    $moduleDir = Join-Path $root "module\edu-agent-module-$d"
    New-Item -ItemType Directory -Force -Path $moduleDir | Out-Null
    $apiSrc = Join-Path $root "micro\edu-agent-module-$d-api"
    $serverSrc = Join-Path $root "micro\edu-agent-module-$d-server"
    if (Test-Path $apiSrc) {
        Move-Item -LiteralPath $apiSrc -Destination $moduleDir
    }
    if (Test-Path $serverSrc) {
        Move-Item -LiteralPath $serverSrc -Destination $moduleDir
    }
    $implSrc = Join-Path $root "monolith\edu-agent-module-$d\src\main\java\com\eduagent\module\$d"
    $implDestParent = Join-Path $moduleDir "edu-agent-module-$d-server\src\main\java\com\eduagent\module"
    if (Test-Path $implSrc) {
        New-Item -ItemType Directory -Force -Path $implDestParent | Out-Null
        Move-Item -LiteralPath $implSrc -Destination $implDestParent
    }
    $legacy = Join-Path $root "monolith\edu-agent-module-$d"
    if (Test-Path $legacy) {
        Remove-Item -LiteralPath $legacy -Recurse -Force
    }
}

foreach ($name in @('edu-agent-common','edu-agent-framework','edu-agent-boot')) {
    $src = Join-Path $root "monolith\$name"
    if (Test-Path $src) { Move-Item -LiteralPath $src -Destination $root }
}
$gateway = Join-Path $root 'micro\edu-agent-gateway'
if (Test-Path $gateway) { Move-Item -LiteralPath $gateway -Destination $root }

$monolithData = Join-Path $root 'monolith\data'
if ((Test-Path $monolithData) -and -not (Test-Path (Join-Path $root 'data'))) {
    Move-Item -LiteralPath $monolithData -Destination $root
}

Write-Output '== root =='
Get-ChildItem $root -Directory | Select-Object -ExpandProperty Name
Write-Output '== module =='
Get-ChildItem (Join-Path $root 'module') -Directory | Select-Object -ExpandProperty Name
Write-Output '== govern server src =='
Get-ChildItem (Join-Path $root 'module\edu-agent-module-govern\edu-agent-module-govern-server\src\main\java') -Directory | Select-Object -ExpandProperty FullName

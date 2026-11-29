# Start SkyWalking OAP for edu-agent-platform2 only (isolated storage DB).
# Docs: D:\yudaoxm\urban-rail-sim2\docs\SkyWalking安装与接入指南.md
$ErrorActionPreference = 'Continue'
$oapHome = 'D:\java\skywalking\apache-skywalking-apm-bin'
$javaHome = 'D:\java\env\jdk17.0.2'
$mysql = 'D:\java\MySql\bin\mysql.exe'
$db = 'skywalking_eduagent'

if (-not (Test-Path (Join-Path $javaHome 'bin\java.exe'))) { throw "JDK17 not found: $javaHome" }
if (-not (Test-Path (Join-Path $oapHome 'bin\oapService.bat'))) { throw "OAP not found: $oapHome" }

# Isolated database for this project (not shared with urban-rail-sim2).
& $mysql -uroot -proot -e "CREATE DATABASE IF NOT EXISTS $db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" 2>$null

# OAP needs a MySQL JDBC driver in oap-libs.
$driver = Get-ChildItem (Join-Path $oapHome 'oap-libs') -Filter 'mysql-connector*.jar' -ErrorAction SilentlyContinue
if (-not $driver) {
    $src = Get-ChildItem 'C:\Users\Lenovo\.m2\repository\com\mysql\mysql-connector-j' -Recurse -Filter 'mysql-connector-j-*.jar' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($src) { Copy-Item $src.FullName (Join-Path $oapHome 'oap-libs') -Force }
}

$env:JAVA_HOME = $javaHome
$env:SW_NAMESPACE = 'eduagent'
$env:SW_STORAGE = 'mysql'
$env:SW_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/$db`?rewriteBatchedStatements=true&allowMultiQueries=true&characterEncoding=UTF-8&allowPublicKeyRetrieval=true&useSSL=false"
$env:SW_DATA_SOURCE_USER = 'root'
$env:SW_DATA_SOURCE_PASSWORD = 'root'

Write-Output "Starting SkyWalking OAP (namespace=eduagent, db=$db)..."
& (Join-Path $oapHome 'bin\oapService.bat')

# Wait for gRPC 11800 and HTTP 12800.
$ok = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    $ports = Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $_.LocalPort -in 11800,12800 }
    if (($ports | Where-Object { $_.LocalPort -eq 11800 }) -and ($ports | Where-Object { $_.LocalPort -eq 12800 })) { $ok = $true; break }
}
if ($ok) { Write-Output 'SkyWalking OAP is UP: 11800(gRPC) 12800(GraphQL)' } else { Write-Output 'SkyWalking OAP did not open 11800/12800 in 120s, check logs in D:\java\skywalking\apache-skywalking-apm-bin\logs' }

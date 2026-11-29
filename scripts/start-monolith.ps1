# 启动单体版（后端 8088）
<#
.SYNOPSIS
    一键启动 EduAgent 单体版后端（1 个进程）。
.DESCRIPTION
    以隐藏窗口后台运行 edu-agent-boot\target\edu-agent-boot-1.0.0.jar。
    脚本无入参；要求已在仓库根目录执行 mvn -DskipTests package。
    工作目录为仓库根目录，H2 数据文件落在其 ./data 下。
    日志位置：<仓库根>\.run\logs\monolith.out.log 与 monolith.err.log。
.NOTES
    启动完成后访问 http://127.0.0.1:8088；
    如需停止全部服务，运行同目录的 stop-all.ps1。
#>
# 任一命令报错即终止，避免半启动状态
$ErrorActionPreference = 'Stop'
# 仓库根目录：scripts 的上一级
$root = Split-Path -Parent $PSScriptRoot
# 单体后端可执行 jar 的绝对路径
$jar = Join-Path $root 'edu-agent-boot\target\edu-agent-boot-1.0.0.jar'
# 缺少 jar 时直接报错，提示先完成打包
if (-not (Test-Path $jar)) {
    throw "未找到 $jar，请先在仓库根目录执行 mvn -DskipTests package"
}
# 日志目录：仓库根下的 .run\logs
$logDir = Join-Path $root '.run\logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

<#
.SYNOPSIS
    定位可用的 JDK 21 及以上版本 java.exe。
.DESCRIPTION
    依次检查 JAVA_HOME、D:\java\env\jdk2*、C:\Users\Lenovo\.jdks，
    对每个候选执行 java -version，主版本号 >= 21 即返回其绝对路径；
    全部不满足时回退到 PATH 中的 java。
.OUTPUTS
    System.String：java 可执行文件路径或命令名 java。
#>
function Resolve-Java21 {
    # 收集候选 JDK 根目录
    $candidates = @()
    # 优先使用显式配置的 JAVA_HOME
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    # 其次扫描本机 D:\java\env 下的 jdk2* 目录，递归定位 java.exe 并回溯到 JDK 根
    $candidates += (Get-ChildItem 'D:\java\env' -Directory -Filter 'jdk2*' -ErrorAction SilentlyContinue | ForEach-Object {
        Get-ChildItem $_.FullName -Recurse -Filter java.exe -ErrorAction SilentlyContinue | ForEach-Object { Split-Path (Split-Path $_.FullName) }
    })
    # 最后扫描 IDEA 默认 JDK 目录
    $candidates += (Get-ChildItem 'C:\Users\Lenovo\.jdks' -Directory -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    foreach ($jdkHome in ($candidates | Where-Object { $_ })) {
        # 拼出 bin\java.exe；不存在则跳过该候选
        $exe = Join-Path $jdkHome 'bin\java.exe'
        if (-not (Test-Path $exe)) { continue }
        # 临时放宽错误策略，避免 java -version 写 stderr 被当作异常
        $prevEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        # 取版本输出首行
        $ver = (& $exe -version 2>&1 | Select-Object -First 1) -join ' '
        $ErrorActionPreference = $prevEap
        # 主版本号 >= 21 才满足虚拟线程（Java 21）要求
        if ($ver -match 'version "(?<maj>\d+)' -and [int]$Matches.maj -ge 21) { return $exe }
    }
    # 兜底：交给 PATH 中的 java
    return 'java'
}

# 解析可用的 Java 21 运行环境
$java = Resolve-Java21

# SkyWalking Java Agent：存在则挂载，用于上报真实链路到本机 OAP
$agentJar = 'D:\java\skywalking\skywalking-agent\skywalking-agent.jar'
$javaArgs = @()
if (Test-Path $agentJar) {
    $javaArgs += "-javaagent:$agentJar"
    # 通过环境变量配置服务名与 OAP 后端地址，供 agent 启动时读取
    $env:SW_AGENT_NAME = 'edu-agent-monolith'
    $env:SW_AGENT_COLLECTOR_BACKEND_SERVICES = '127.0.0.1:11800'
} else {
    # agent 不存在时跳过埋点，不影响单体正常启动
    Write-Output "未找到 SkyWalking Agent：$agentJar，已跳过链路埋点（不影响启动）"
}
$javaArgs += '-jar', $jar

# 隐藏窗口后台启动；工作目录为仓库根目录，保证 H2 相对路径 ./data 正确
$process = Start-Process -FilePath $java -ArgumentList $javaArgs `
    -WorkingDirectory $root `
    -RedirectStandardOutput (Join-Path $logDir 'monolith.out.log') `
    -RedirectStandardError (Join-Path $logDir 'monolith.err.log') `
    -WindowStyle Hidden -PassThru
# 输出进程号与访问地址
Write-Output "单体版已启动 PID=$($process.Id)  http://127.0.0.1:8088"



# 启动微服务版（网关 9080 + system 9081 + agent 9082 + chat 9083 + knowledge 9084 + govern 9085 + teaching 9086）
<#
.SYNOPSIS
    一键启动 EduAgent 微服务版（共 7 个进程）。
.DESCRIPTION
    依次以隐藏窗口后台启动 gateway 9080、system 9081、agent 9082、
    chat 9083、knowledge 9084、govern 9085、teaching 9086。
    脚本无入参；要求已在仓库根目录执行 mvn -DskipTests package 生成各域 exec jar。
    工作目录为仓库根目录，jar 与日志均基于该目录定位。
    日志位置：<仓库根>\.run\logs\<服务名>.out.log 与 .err.log。
.NOTES
    启动完成后访问网关 http://127.0.0.1:9080；
    如需停止全部服务，运行同目录的 stop-all.ps1。
#>
# 任一命令报错即终止，避免半启动状态
$ErrorActionPreference = 'Stop'
# 仓库根目录：scripts 的上一级
$root = Split-Path -Parent $PSScriptRoot
# 日志目录：仓库根下的 .run\logs（已存在则复用）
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
    # 收集候选 JDK 根目录（去重前先允许重复，最后过滤空值）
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
        # 取版本输出首行，格式如 openjdk version "21.0.2"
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
# 各服务 jar 的公共父目录
$workDir = $root

# 服务清单：name 用于日志命名，jar 为相对 micro 的产物路径，port 为对外端口
$services = @(
    @{ name = 'gateway';    jar = 'edu-agent-gateway\target\edu-agent-gateway-1.0.0.jar';                                                   port = 9080 },
    @{ name = 'system';     jar = 'module\edu-agent-module-system\edu-agent-module-system-server\target\edu-agent-module-system-server-1.0.0-exec.jar';             port = 9081 },
    @{ name = 'agent';      jar = 'module\edu-agent-module-agent\edu-agent-module-agent-server\target\edu-agent-module-agent-server-1.0.0-exec.jar';               port = 9082 },
    @{ name = 'chat';       jar = 'module\edu-agent-module-chat\edu-agent-module-chat-server\target\edu-agent-module-chat-server-1.0.0-exec.jar';                   port = 9083 },
    @{ name = 'knowledge';  jar = 'module\edu-agent-module-knowledge\edu-agent-module-knowledge-server\target\edu-agent-module-knowledge-server-1.0.0-exec.jar';   port = 9084 },
    @{ name = 'govern';     jar = 'module\edu-agent-module-govern\edu-agent-module-govern-server\target\edu-agent-module-govern-server-1.0.0-exec.jar';             port = 9085 },
    @{ name = 'teaching';   jar = 'module\edu-agent-module-teaching\edu-agent-module-teaching-server\target\edu-agent-module-teaching-server-1.0.0-exec.jar';       port = 9086 }
)

# SkyWalking Java Agent：存在则每个服务都挂载，服务名按 edu-agent-<服务名> 区分
$agentJar = 'D:\java\skywalking\skywalking-agent\skywalking-agent.jar'
$agentAvailable = Test-Path $agentJar
if (-not $agentAvailable) {
    # agent 不存在时跳过埋点，不影响各服务正常启动
    Write-Output "未找到 SkyWalking Agent：$agentJar，已跳过链路埋点（不影响启动）"
}

# 按清单顺序逐个启动（gateway 排第一，但其下游容错由 502 兜底，实际以就绪为准）
foreach ($svc in $services) {
    $jarPath = Join-Path $workDir $svc.jar
    # 缺少 jar 时直接报错，提示先完成打包
    if (-not (Test-Path $jarPath)) {
        throw "未找到 $jarPath，请先在仓库根目录执行 mvn -DskipTests package"
    }
    # 组装启动参数：可选 agent + 服务 jar
    $javaArgs = @()
    if ($agentAvailable) {
        $javaArgs += "-javaagent:$agentJar"
        # 通过环境变量下发服务名与 OAP 后端地址，避免污染其他进程
        $env:SW_AGENT_NAME = "edu-agent-$($svc.name)"
        $env:SW_AGENT_COLLECTOR_BACKEND_SERVICES = '127.0.0.1:11800'
    }
    $javaArgs += '-jar', $jarPath
    # 隐藏窗口后台启动，标准输出/错误分别重定向到日志文件
    $p = Start-Process -FilePath $java -ArgumentList $javaArgs `
        -WorkingDirectory $workDir `
        -RedirectStandardOutput (Join-Path $logDir "$($svc.name).out.log") `
        -RedirectStandardError (Join-Path $logDir "$($svc.name).err.log") `
        -WindowStyle Hidden -PassThru
    # 打印服务名、进程号与访问地址，便于核对启动结果
    Write-Output ("{0,-10} PID={1,-7} http://127.0.0.1:{2}" -f $svc.name, $p.Id, $svc.port)
}
# 提示统一入口（网关）
Write-Output '微服务版启动中，网关地址 http://127.0.0.1:9080'



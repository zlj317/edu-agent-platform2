# 停止单体版与微服务版占用的端口
<#
.SYNOPSIS
    停止单体版与微服务版占用的全部端口。
.DESCRIPTION
    脚本无入参；按端口清单查找处于 Listen 状态的进程并强制结束，
    覆盖 8088（单体后端）、9080（网关）、9081~9086（六个领域服务）。
    仅处理本机监听端口，不涉及容器编排（Docker 请用 docker compose down）。
#>
# 需要释放的端口清单：8088 单体；9080 网关；9081~9086 六个微服务
$ports = @(8088, 9080, 9081, 9082, 9083, 9084, 9085, 9086)
foreach ($port in $ports) {
    # 查询该端口的监听连接；无监听时静默跳过
    $conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($conn) {
        # 强制结束占用进程（-ErrorAction SilentlyContinue 容忍权限不足等异常）
        Stop-Process -Id $conn.OwningProcess -Force -ErrorAction SilentlyContinue
        # 打印已释放的端口与对应进程号
        Write-Output "已停止端口 $port (PID=$($conn.OwningProcess))"
    }
}

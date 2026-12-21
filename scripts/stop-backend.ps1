# 停掉本项目正在运行的后端（仅匹配 java 进程），避免 Windows 下 jar 被占用导致构建失败。
# 由 Maven 的 pre-clean / prepare-package 阶段自动调用，也可以手动执行。
$ErrorActionPreference = 'SilentlyContinue'

$procs = Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" | Where-Object {
    $_.CommandLine -and (
        $_.CommandLine -match 'YunpictureBackendApplication' -or
        $_.CommandLine -match '-jar\s+["'']?[^"'']*yunpicture[^"'']*\.jar'
    ) -and $_.CommandLine -notmatch 'classworlds\.launcher'
}

if ($procs) {
    $ids = @($procs | ForEach-Object { $_.ProcessId })
    $procs | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Seconds 2
    Write-Host "Stopped yunpicture backend process(es): $($ids -join ', ')"
} else {
    Write-Host 'No running yunpicture backend found.'
}

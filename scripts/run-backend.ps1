# 用 JDK 21 启动已打包的后端（local profile）。
# 用法：在项目根目录执行 .\scripts\run-backend.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

# 优先使用 JAVA_HOME；若不可用则回退到本机 JDK 21 路径
$jdk = $env:JAVA_HOME
$java = if ($jdk) { Join-Path $jdk 'bin\java.exe' } else { $null }
if (-not $java -or -not (Test-Path $java)) {
    $jdk = 'C:\Users\YYMMDCC\.jdks\ms-21.0.8'
    $java = Join-Path $jdk 'bin\java.exe'
}
if (-not (Test-Path $java)) {
    throw "找不到 JDK 21 的 java.exe，请检查 JAVA_HOME: $jdk"
}

$jar = Join-Path $root 'target\yunpicture-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path $jar)) {
    throw "找不到 $jar，请先执行 mvn clean package -DskipTests（或使用 VS Code 的后端重新构建任务）"
}

& $java -jar $jar --spring.profiles.active=local

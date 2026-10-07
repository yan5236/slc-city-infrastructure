# 在启动任何 JVM 前隔离本机缓存；所有参数原样传递给 Gradle Wrapper。
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path $PSScriptRoot -Parent
$taskConfigPath = Join-Path $taskRoot '.local/environment.json'
if (-not (Test-Path $taskConfigPath)) { throw '请按 README 创建 .local/environment.json，指定非 C 盘 Gradle 缓存和 JDK。' }
$taskConfig = Get-Content -Raw -Encoding UTF8 $taskConfigPath | ConvertFrom-Json

# 将配置路径转为绝对路径并拒绝 C 盘，防止缓存和临时文件占用系统盘。
function Resolve-BuildPath([string]$Value) {
    if (-not [IO.Path]::IsPathRooted($Value)) { $Value = Join-Path $taskRoot $Value }
    $resolved = [IO.Path]::GetFullPath($Value)
    if ($resolved -match '^[cC]:') { throw "构建写入路径禁止使用 C 盘：$resolved" }
    return $resolved
}
$taskCache = Resolve-BuildPath $taskConfig.gradleUserHome
$taskJava25 = Resolve-BuildPath $taskConfig.java25
$taskJava17 = Resolve-BuildPath $taskConfig.java17
$taskJava21 = Resolve-BuildPath $taskConfig.java21
$taskTemp = Resolve-BuildPath (Join-Path $taskRoot '.local/tmp')
$taskHome = Resolve-BuildPath (Join-Path $taskRoot '.local/home')
foreach ($taskPath in @($taskCache, $taskTemp, $taskHome)) { New-Item -ItemType Directory -Force $taskPath | Out-Null }
foreach ($taskJdk in @($taskJava17, $taskJava21, $taskJava25)) {
    if (-not (Test-Path (Join-Path $taskJdk 'bin/javac.exe'))) { throw "JDK 不完整：$taskJdk" }
}
$env:GRADLE_USER_HOME = $taskCache
# Gradle 启动链固定用已验证的 JDK 21；JDK 25 保留为 26.1 工具链，避免本机 25 启动链误判 ZIP 为只读。
$env:JAVA_HOME = $taskJava21
$env:TEMP = $taskTemp
$env:TMP = $taskTemp
$env:APPDATA = Join-Path $taskHome 'AppData/Roaming'
$env:LOCALAPPDATA = Join-Path $taskHome 'AppData/Local'
$env:JAVA_TOOL_OPTIONS = "-Duser.home=$taskHome -Djava.io.tmpdir=$taskTemp -XX:-UsePerfData"
$taskJvmArgs = @('--enable-native-access=ALL-UNNAMED', '-Xmx3G', '-Dfile.encoding=UTF-8', "-Duser.home=$taskHome", "-Djava.io.tmpdir=$taskTemp", '-XX:-UsePerfData')
$taskWrapperArgs = @('--enable-native-access=ALL-UNNAMED', "-Dgradle.user.home=$taskCache")
if ($taskConfig.proxy) {
    $taskProxy = [uri]$taskConfig.proxy
    if ($taskProxy.Scheme -ne 'http' -or $taskProxy.UserInfo) { throw '代理必须是无内嵌凭据的 HTTP 代理地址。' }
    $taskProxyArgs = @("-Dhttp.proxyHost=$($taskProxy.Host)", "-Dhttp.proxyPort=$($taskProxy.Port)", "-Dhttps.proxyHost=$($taskProxy.Host)", "-Dhttps.proxyPort=$($taskProxy.Port)", '-Dhttp.nonProxyHosts=localhost|127.*|[::1]')
    $taskWrapperArgs += $taskProxyArgs
    $taskJvmArgs += $taskProxyArgs
    $env:JAVA_TOOL_OPTIONS += ' ' + ($taskProxyArgs -join ' ')
}
# 生成本机 Gradle 属性，使 IDEA 的工具接口与命令行使用相同工具链和 JVM 路径。
$taskProperties = Get-Content (Join-Path $taskRoot 'gradle/project.properties') -Encoding UTF8 | Where-Object { $_ -notmatch '^org.gradle.jvmargs=' }
$taskPathProperties = @(
    "org.gradle.jvmargs=$($taskJvmArgs -join ' ')",
    "org.gradle.java.home=$taskJava21",
    "systemProp.user.home=$taskHome",
    "systemProp.java.io.tmpdir=$taskTemp",
    'org.gradle.java.installations.auto-detect=false',
    "org.gradle.java.installations.paths=$taskJava17,$taskJava21,$taskJava25"
)
[IO.File]::WriteAllText((Join-Path $taskRoot 'gradle.properties'), (($taskProperties -join "`n") + "`n" + ($taskPathProperties -join "`n").Replace('\', '/') + "`n"), [Text.UTF8Encoding]::new($false))
New-Item -ItemType Directory -Force (Join-Path $taskRoot '.gradle') | Out-Null
[IO.File]::WriteAllText((Join-Path $taskRoot '.gradle/config.properties'), ('java.home=' + $taskJava21.Replace('\', '/') + "`n"), [Text.UTF8Encoding]::new($false))
$taskWrapperArgs += @('-classpath', (Join-Path $taskRoot 'gradle/wrapper/gradle-wrapper.jar'), 'org.gradle.wrapper.GradleWrapperMain')
$taskWrapperArgs += @('-g', $taskCache, "-Dorg.gradle.jvmargs=$($taskJvmArgs -join ' ')", '-Dorg.gradle.java.installations.auto-detect=false', '-Dorg.gradle.java.installations.auto-download=false', "-Dorg.gradle.java.installations.paths=$taskJava17,$taskJava21,$taskJava25")
Push-Location $taskRoot
try {
    & (Join-Path $taskJava21 'bin/java.exe') @taskWrapperArgs @args
    exit $LASTEXITCODE
} finally { Pop-Location }

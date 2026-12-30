param(
    [Parameter(Mandatory = $true)][string]$ColorsJson,
    [string]$Name = "custom",
    [string]$Java = ""
)
$ErrorActionPreference = "Stop"
$callerDir = (Get-Location).Path
$root = Split-Path -Parent $PSScriptRoot
if (Test-Path -LiteralPath $ColorsJson) {
    $colorsPath = (Resolve-Path -LiteralPath $ColorsJson).Path
} elseif (Test-Path -LiteralPath (Join-Path $callerDir $ColorsJson)) {
    $colorsPath = (Resolve-Path -LiteralPath (Join-Path $callerDir $ColorsJson)).Path
} else {
    throw "apply-scheme.ps1: colors.json не найден: $ColorsJson"
}
Set-Location -LiteralPath $root
if ([string]::IsNullOrWhiteSpace($Java)) {
    if (Test-Path -LiteralPath (Join-Path $root "runtime\bin\java.exe")) {
        $Java = Join-Path $root "runtime\bin\java.exe"
    } elseif (Test-Path -LiteralPath (Join-Path $root "runtime\jdk\bin\java.exe")) {
        $Java = Join-Path $root "runtime\jdk\bin\java.exe"
    } else {
        $Java = "java"
    }
}
function Invoke-Step([string]$label, [scriptblock]$action) {
    & $action
    if ($LASTEXITCODE -ne 0) { throw "apply-scheme.ps1: шаг '$label' завершился с кодом $LASTEXITCODE" }
}
function Invoke-Java([string[]]$arguments) {
    & $Java "-Djava.awt.headless=true" @arguments
    if ($LASTEXITCODE -ne 0) { throw "apply-scheme.ps1: java завершился с кодом $LASTEXITCODE" }
}

Write-Host "== 1/7 build jar (code + old resources)"
Invoke-Step "build" { cmd /c build.bat }

Write-Host "== 2/7 set factory defaults from $colorsPath"
Invoke-Java @("-cp", "color-picker.jar", "tools\SetDefaultScheme.java", $colorsPath,
    "--out", "assets\default_scheme.json", "--name", $Name)

$tmp = Join-Path $env:TEMP "kilo\colorpicker-scheme"
New-Item -ItemType Directory -Force -Path $tmp | Out-Null
$sideFrame = Join-Path $tmp "side_frame.png"

Write-Host "== 3/7 render side-view master (yaw 0, pitch 7, zoom 0.55)"
Invoke-Java @("-jar", "color-picker.jar", "--stand-poster", $sideFrame, "--size", "1024x1024",
    "--yaw", "0", "--pitch", "7", "--zoom", "0.55", "--theme", "wildberries",
    "--colors", "assets\default_scheme.json")
Invoke-Java @("-cp", "color-picker.jar", "tools\RenderIconMaster.java", $sideFrame,
    "assets\app_icon_wb.png")
Copy-Item -LiteralPath "assets\app_icon_wb.png" -Destination "assets\app_icon.png" -Force

Write-Host "== 4/7 render transparent 3D system master (yaw 35, pitch 18, zoom 0.58)"
Invoke-Java @("-jar", "color-picker.jar", "--stand-poster", "assets\app_icon_app.png",
    "--size", "1024x1024", "--yaw", "35", "--pitch", "18", "--zoom", "0.58",
    "--theme", "wildberries", "--transparent", "--colors", "assets\default_scheme.json")

Write-Host "== 5/7 regenerate Windows ICO and verify macOS iconset PNG set"
Invoke-Java @("-cp", "color-picker.jar", "tools\RenderIconIco.java", "assets\app_icon.ico",
    "assets\app_icon_app.png")
$iconset = Join-Path $tmp "AppIcon.iconset"
Invoke-Java @("-cp", "color-picker.jar", "mac\tools\RenderIcon.java", $iconset,
    "assets\app_icon_app.png")
$pngs = @(Get-ChildItem -LiteralPath $iconset -Filter *.png)
if ($pngs.Count -ne 10) { throw "apply-scheme.ps1: iconset должен содержать 10 PNG, найдено $($pngs.Count)" }

Write-Host "== 6/7 rebuild jar (embeds new scheme, masters and ICO)"
Invoke-Step "build-final" { cmd /c build.bat }

Write-Host "== 7/7 self-tests"
$testOutput = & $Java "-Djava.awt.headless=true" -jar color-picker.jar --test 2>&1
$testOutput | Select-Object -Last 6 | ForEach-Object { Write-Host $_ }
if ($LASTEXITCODE -ne 0) { throw "apply-scheme.ps1: --test завершился с кодом $LASTEXITCODE" }

Write-Host "== Result"
Get-ChildItem assets\default_scheme.json, assets\app_icon_wb.png, assets\app_icon.png,
    assets\app_icon_app.png, assets\app_icon.ico | ForEach-Object {
    "{0}  {1}  {2}" -f (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash, $_.Length, $_.Name
}
Write-Host "macOS: sh mac/build-app.sh (пересоберёт .app и проверит AppIcon.icns в бандле) или sh mac/make-icon.sh"

param(
    [Parameter(Mandatory = $true)][string]$Root,
    [Parameter(Mandatory = $true)][string]$Tmp,
    [Parameter(Mandatory = $true)][string]$Javac,
    [Parameter(Mandatory = $true)][string]$Jar
)
$ErrorActionPreference = 'Stop'
$classes = Join-Path $Tmp 'classes'
$fat = Join-Path $Tmp 'fat'
New-Item -ItemType Directory -Force -Path $classes, $fat | Out-Null
$libDir = Join-Path $Root 'lib'

# 1. Список исходников и компиляция
$sources = @(Get-ChildItem -LiteralPath (Join-Path $Root 'src') -Recurse -Filter *.java | ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' })
$srcList = Join-Path $Tmp 'sources.txt'
[IO.File]::WriteAllLines($srcList, [string[]]$sources, (New-Object Text.UTF8Encoding $false))
$classPath = Join-Path $Root 'lib\*'
& $Javac --release 17 -encoding UTF-8 -cp $classPath -d $classes "@$srcList"
if ($LASTEXITCODE -ne 0) { throw "javac failed with code $LASTEXITCODE" }

# 2. Распаковка библиотек в один каталог (с проверкой дублей)
Add-Type -AssemblyName System.IO.Compression.FileSystem
$jars = @(
    'flatlaf-3.8.jar',
    'gdx-1.14.2.jar',
    'gdx-jnigen-loader-2.5.2.jar',
    'gdx-backend-lwjgl3-1.14.2.jar',
    'gdx-platform-1.14.2-natives-desktop.jar',
    'lwjgl-3.3.3.jar',
    'lwjgl-3.3.3-natives-windows.jar',
    'lwjgl-3.3.3-natives-macos-arm64.jar',
    'lwjgl-glfw-3.3.3.jar',
    'lwjgl-glfw-3.3.3-natives-windows.jar',
    'lwjgl-glfw-3.3.3-natives-macos-arm64.jar',
    'lwjgl-opengl-3.3.3.jar',
    'lwjgl-opengl-3.3.3-natives-windows.jar',
    'lwjgl-opengl-3.3.3-natives-macos-arm64.jar',
    'lwjgl-openal-3.3.3.jar',
    'hid4java-0.8.0.jar',
    'jna-5.14.0.jar'
)
$number = 0
foreach ($jarName in $jars) {
    $jarPath = Join-Path $libDir $jarName
    if (-not (Test-Path -LiteralPath $jarPath)) { throw "Missing jar: $jarPath" }
    $base = [IO.Path]::GetFileNameWithoutExtension($jarName)
    $unpack = Join-Path $Tmp ("u" + $number)
    $number++
    [IO.Compression.ZipFile]::ExtractToDirectory($jarPath, $unpack)
    foreach ($file in Get-ChildItem -LiteralPath $unpack -Recurse -File) {
        $rel = $file.FullName.Substring($unpack.Length + 1)
        if ($rel -ieq 'META-INF\MANIFEST.MF') { continue }
        if ($file.Name -ieq 'module-info.class') { continue }
        if ($file.Name -match '\.(SF|RSA|DSA)$') { continue }
        $isVersioned = $rel -like 'META-INF\versions\*'
        if ($isVersioned -and $jarName -notlike 'flatlaf-*') { continue }
        if ((-not $isVersioned) -and ($rel -like 'META-INF\*') -and ($rel -notlike 'META-INF\services\*')) {
            $rel = 'META-INF\' + $base + '\' + $rel.Substring('META-INF\'.Length)
        }
        $target = Join-Path $fat $rel
        $directory = Split-Path -Parent $target
        if (-not (Test-Path -LiteralPath $directory)) {
            New-Item -ItemType Directory -Force -Path $directory | Out-Null
        }
        if (Test-Path -LiteralPath $target) {
            $hashNew = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
            $hashOld = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
            if ($hashNew -ne $hashOld) { throw "Duplicate with different content: $rel (jar $jarName)" }
            continue
        }
        Copy-Item -LiteralPath $file.FullName -Destination $target
    }
}

# 3. Классы приложения, лицензии, ресурсы
Copy-Item -Path (Join-Path $classes '*') -Destination $fat -Recurse -Force
foreach ($license in Get-ChildItem -LiteralPath $libDir -File | Where-Object { $_.Name -match '^(LICENSE|NOTICE)' }) {
    Copy-Item -LiteralPath $license.FullName -Destination (Join-Path $fat 'META-INF') -Force
}
if (Test-Path -LiteralPath (Join-Path $Root 'assets')) {
    Copy-Item -LiteralPath (Join-Path $Root 'assets') -Destination (Join-Path $fat 'assets') -Recurse
}

# 4. Манифест и jar
$manifest = Join-Path $Tmp 'MANIFEST.MF'
$text = "Manifest-Version: 1.0`r`nMain-Class: ru.macstudio.colorpicker.ColorPickerApp`r`nImplementation-Title: Mac Studio Color Picker`r`nImplementation-Version: 1.0`r`nMulti-Release: true`r`n`r`n"
[IO.File]::WriteAllText($manifest, $text, [Text.Encoding]::GetEncoding(28591))
$out = Join-Path $Root 'color-picker.jar'
if (Test-Path -LiteralPath $out) { Remove-Item -LiteralPath $out -Force }
& $Jar --create --file $out --manifest $manifest -C $fat .
if ($LASTEXITCODE -ne 0) { throw "jar failed with code $LASTEXITCODE" }
Write-Output "Packed: $out"

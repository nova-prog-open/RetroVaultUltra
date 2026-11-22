[CmdletBinding()]
param(
    [ValidateSet('arm64-v8a')]
    [string]$Abi = 'arm64-v8a',
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$manifestPath = Join-Path $PSScriptRoot 'store-cores-manifest.json'
$checksumsPath = Join-Path $PSScriptRoot 'store-cores-checksums.json'
$localCorePackDir = Join-Path $projectRoot "corepack-local\src\main\jniLibs\$Abi"
$destination = Join-Path $projectRoot "app\src\store\jniLibs\$Abi"
$baseUrl = "https://buildbot.libretro.com/nightly/android/latest/$Abi"
$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json

$readelf = $null
if ($env:LOCALAPPDATA) {
    $ndkRoot = Join-Path $env:LOCALAPPDATA 'Android\Sdk\ndk'
    if (Test-Path -LiteralPath $ndkRoot) {
        $readelf = Get-ChildItem -Path $ndkRoot -Filter 'llvm-readelf.exe' -Recurse -ErrorAction SilentlyContinue |
            Select-Object -First 1 -ExpandProperty FullName
    }
}
if (-not $readelf) {
    throw 'No se encontró llvm-readelf.exe en Android SDK NDK para validar alineación ELF de 16 KB.'
}

function Test-Elf16KbArm64 {
    param([string]$SoPath, [string]$CoreId, [string]$ReadElfExe)

    $bytes = [IO.File]::ReadAllBytes($SoPath)
    if ($bytes.Length -lt 20 -or $bytes[0] -ne 0x7f -or $bytes[1] -ne 0x45 -or $bytes[2] -ne 0x4c -or $bytes[3] -ne 0x46) {
        throw "El binario de $CoreId no tiene cabecera ELF válida."
    }
    $machine = [int]$bytes[18] -bor ([int]$bytes[19] -shl 8)
    if ($machine -ne 183) {
        throw "El binario de $CoreId no es ARM64 (e_machine=$machine)."
    }

    $loadLines = & $ReadElfExe -l $SoPath 2>$null | Select-String '^\s*LOAD\s'
    if (-not $loadLines) {
        throw "No se encontraron segmentos LOAD en $CoreId."
    }
    $aligns = @()
    foreach ($line in $loadLines) {
        $align = ($line.Line.Trim() -split '\s+')[-1]
        $aligns += $align
        if ($align -ne '0x4000') {
            throw "Segmento LOAD de $CoreId no está alineado a 16 KB ($align != 0x4000)."
        }
    }
    return ($aligns -join ',')
}

New-Item -ItemType Directory -Path $destination -Force | Out-Null
$results = @()

foreach ($core in $manifest) {
    $target = Join-Path $destination $core.library
    $localReuse = Join-Path $localCorePackDir $core.library

    if ((Test-Path -LiteralPath $target) -and -not $Force) {
        $alignInfo = Test-Elf16KbArm64 -SoPath $target -CoreId $core.id -ReadElfExe $readelf
        $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        Write-Host "[skip] $($core.id) -> $($core.library) (align=$alignInfo)"
        $results += [pscustomobject]@{
            id      = $core.id
            library = $core.library
            license = $core.license
            sha256  = $hash
            bytes   = (Get-Item -LiteralPath $target).Length
            align   = $alignInfo
        }
        continue
    }

    if ((Test-Path -LiteralPath $localReuse) -and -not $Force) {
        $alignInfo = Test-Elf16KbArm64 -SoPath $localReuse -CoreId $core.id -ReadElfExe $readelf
        Copy-Item -LiteralPath $localReuse -Destination $target -Force
        $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        Write-Host "[reuse] $($core.id) -> $($core.library) (align=$alignInfo)"
        $results += [pscustomobject]@{
            id      = $core.id
            library = $core.library
            license = $core.license
            sha256  = $hash
            bytes   = (Get-Item -LiteralPath $target).Length
            align   = $alignInfo
        }
        continue
    }

    $tempDir = Join-Path ([IO.Path]::GetTempPath()) ("retrovault-store-core-" + [Guid]::NewGuid().ToString('N'))
    $zipPath = Join-Path $tempDir $core.archive
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null
    try {
        $url = "$baseUrl/$($core.archive)"
        Write-Host "[download] $($core.id) <- $url"
        Invoke-WebRequest -Uri $url -OutFile $zipPath -UseBasicParsing -TimeoutSec 180
        Expand-Archive -LiteralPath $zipPath -DestinationPath $tempDir -Force
        $source = Get-ChildItem -LiteralPath $tempDir -Filter '*.so' -File -Recurse | Select-Object -First 1
        if ($null -eq $source) {
            throw "El ZIP de $($core.id) no contiene una librería .so."
        }

        $alignInfo = Test-Elf16KbArm64 -SoPath $source.FullName -CoreId $core.id -ReadElfExe $readelf
        Copy-Item -LiteralPath $source.FullName -Destination $target -Force
        $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        Write-Host "[ok] $($core.id) -> $($core.library) (align=$alignInfo)"
        $results += [pscustomobject]@{
            id      = $core.id
            library = $core.library
            license = $core.license
            sha256  = $hash
            bytes   = (Get-Item -LiteralPath $target).Length
            align   = $alignInfo
        }
    }
    finally {
        $resolvedTemp = [IO.Path]::GetFullPath($tempDir)
        $systemTemp = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
        if ($resolvedTemp.StartsWith($systemTemp, [StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $resolvedTemp)) {
            Remove-Item -LiteralPath $resolvedTemp -Recurse -Force
        }
    }
}

$results | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $checksumsPath -Encoding utf8
Write-Host "Store cores listos: $($results.Count) cores en $destination. Checksums: $checksumsPath"

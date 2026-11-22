[CmdletBinding()]
param(
    [ValidateSet('arm64-v8a')]
    [string]$Abi = 'arm64-v8a',
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$manifestPath = Join-Path $PSScriptRoot 'corepack-manifest.json'
$destination = Join-Path $projectRoot "corepack-local\src\main\jniLibs\$Abi"
$baseUrl = "https://buildbot.libretro.com/nightly/android/latest/$Abi"
$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json

New-Item -ItemType Directory -Path $destination -Force | Out-Null
$results = @()

foreach ($core in $manifest) {
    $target = Join-Path $destination $core.library
    if ((Test-Path -LiteralPath $target) -and -not $Force) {
        $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        Write-Host "[skip] $($core.id) -> $($core.library)"
        $results += [pscustomobject]@{ id=$core.id; library=$core.library; sha256=$hash; bytes=(Get-Item -LiteralPath $target).Length }
        continue
    }

    $tempDir = Join-Path ([IO.Path]::GetTempPath()) ("superretro-core-" + [Guid]::NewGuid().ToString('N'))
    $zipPath = Join-Path $tempDir $core.archive
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null
    try {
        $url = "$baseUrl/$($core.archive)"
        Write-Host "[download] $($core.id) <- $url"
        Invoke-WebRequest -Uri $url -OutFile $zipPath -UseBasicParsing -TimeoutSec 180
        Expand-Archive -LiteralPath $zipPath -DestinationPath $tempDir -Force
        $source = Get-ChildItem -LiteralPath $tempDir -Filter '*.so' -File -Recurse | Select-Object -First 1
        if ($null -eq $source) { throw "El ZIP de $($core.id) no contiene una librería .so" }

        $bytes = [IO.File]::ReadAllBytes($source.FullName)
        if ($bytes.Length -lt 20 -or $bytes[0] -ne 0x7f -or $bytes[1] -ne 0x45 -or $bytes[2] -ne 0x4c -or $bytes[3] -ne 0x46) {
            throw "El binario de $($core.id) no tiene cabecera ELF válida"
        }
        $machine = [int]$bytes[18] -bor ([int]$bytes[19] -shl 8)
        if ($machine -ne 183) { throw "El binario de $($core.id) no es ARM64 (e_machine=$machine)" }

        Copy-Item -LiteralPath $source.FullName -Destination $target -Force
        $hash = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
        $results += [pscustomobject]@{ id=$core.id; library=$core.library; sha256=$hash; bytes=(Get-Item -LiteralPath $target).Length }
        Write-Host "[ok] $($core.id) -> $($core.library)"
    }
    finally {
        $resolvedTemp = [IO.Path]::GetFullPath($tempDir)
        $systemTemp = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
        if ($resolvedTemp.StartsWith($systemTemp, [StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $resolvedTemp)) {
            Remove-Item -LiteralPath $resolvedTemp -Recurse -Force
        }
    }
}

$checksumsPath = Join-Path $destination 'corepack-checksums.json'
$results | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $checksumsPath -Encoding utf8
Write-Host "Core-Pack listo: $($results.Count) cores. Checksums: $checksumsPath"

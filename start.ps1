$ErrorActionPreference = 'Stop'

$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $rootDir 'backend'
$frontendDir = Join-Path $rootDir 'frontend'
$backendJar = Join-Path $backendDir 'target\backend-0.0.1-SNAPSHOT.jar'

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
  Write-Error 'npm is not installed or not in PATH.'
}

if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
  npm --prefix $frontendDir ci
  if ($LASTEXITCODE -ne 0) { exit 1 }
}

# Resolve Java executable path when Java is not available in PATH.
function Resolve-JavaExe {
  $javaCmd = Get-Command java -ErrorAction SilentlyContinue
  if ($javaCmd) {
    return $javaCmd.Source
  }

  if ($env:JAVA_HOME) {
    $javaFromHome = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (Test-Path $javaFromHome) {
      return $javaFromHome
    }
  }

  $jdkBins = Get-ChildItem -Path (Join-Path $HOME '.jdk') -Filter 'java.exe' -Recurse -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending

  if ($jdkBins -and $jdkBins.Count -gt 0) {
    return $jdkBins[0].FullName
  }

  return $null
}

Write-Host 'Starting backend on http://localhost:8080 ...'
$mvnCmd = Get-Command mvn -ErrorAction SilentlyContinue
if ($mvnCmd) {
  $backendJob = Start-Job -ScriptBlock {
    param($dir)
    Set-Location $dir
    mvn spring-boot:run
  } -ArgumentList $backendDir
} else {
  $javaExe = Resolve-JavaExe
  if (-not $javaExe) {
    Write-Error 'Neither Maven (mvn) nor Java was found. Install Maven or Java 21 and retry.'
  }

  if (-not (Test-Path $backendJar)) {
    Write-Error "Maven is missing and backend JAR not found at: $backendJar. Build once with Maven on a machine that has it."
  }

  Write-Host 'Maven not found. Falling back to prebuilt backend JAR.'
  $backendJob = Start-Job -ScriptBlock {
    param($javaPath, $jarPath)
    & $javaPath -jar $jarPath
  } -ArgumentList $javaExe, $backendJar
}

Write-Host 'Starting frontend (Vite will print assigned local URL) ...'
$frontendJob = Start-Job -ScriptBlock {
  param($dir)
  npm --prefix $dir run dev
} -ArgumentList $frontendDir

Write-Host ''
Write-Host 'Services started.'
Write-Host ('Frontend Job Id: {0}' -f $frontendJob.Id)
Write-Host ('Backend Job Id:  {0}' -f $backendJob.Id)
Write-Host 'Press Ctrl+C to stop both.'
Write-Host ''

try {
  Wait-Job -Any -Id @($frontendJob.Id, $backendJob.Id) | Out-Null
} finally {
  Write-Host ''
  Write-Host 'Stopping services...'
  Stop-Job -Id $frontendJob.Id -ErrorAction SilentlyContinue
  Stop-Job -Id $backendJob.Id -ErrorAction SilentlyContinue
  Receive-Job -Id $frontendJob.Id -ErrorAction SilentlyContinue | Out-Host
  Receive-Job -Id $backendJob.Id -ErrorAction SilentlyContinue | Out-Host
  Remove-Job -Id $frontendJob.Id -ErrorAction SilentlyContinue
  Remove-Job -Id $backendJob.Id -ErrorAction SilentlyContinue
}

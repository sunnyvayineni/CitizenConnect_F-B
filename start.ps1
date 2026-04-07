$ErrorActionPreference = 'Stop'

$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $rootDir 'backend'
$frontendDir = Join-Path $rootDir 'frontend'

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
  Write-Error 'npm is not installed or not in PATH.'
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
  Write-Error 'Maven (mvn) is not installed or not in PATH.'
}

Write-Host 'Starting backend on http://localhost:8080 ...'
$backendJob = Start-Job -ScriptBlock {
  param($dir)
  Set-Location $dir
  mvn spring-boot:run
} -ArgumentList $backendDir

Write-Host 'Starting frontend on http://localhost:5173 ...'
$frontendJob = Start-Job -ScriptBlock {
  param($dir)
  Set-Location $dir
  npm run dev
} -ArgumentList $frontendDir

Write-Host ''
Write-Host 'Services started.'
Write-Host ('Frontend Job Id: {0}' -f $frontendJob.Id)
Write-Host ('Backend Job Id:  {0}' -f $backendJob.Id)
Write-Host 'Press Ctrl+C to stop both.'
Write-Host ''

try {
  while ($true) {
    Start-Sleep -Seconds 2
    $f = Get-Job -Id $frontendJob.Id
    $b = Get-Job -Id $backendJob.Id

    if ($f.State -in @('Failed', 'Completed', 'Stopped') -or $b.State -in @('Failed', 'Completed', 'Stopped')) {
      break
    }
  }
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

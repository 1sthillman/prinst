# ADB Kurulum Script
Write-Host "ADB Kuruluyor..." -ForegroundColor Cyan

# Android SDK platform-tools indir
$url = "https://dl.google.com/android/repository/platform-tools-latest-windows.zip"
$output = "$env:TEMP\platform-tools.zip"
$extractPath = "$env:LOCALAPPDATA\Android\Sdk"

Write-Host "Indiriliyor..." -ForegroundColor Yellow
Invoke-WebRequest -Uri $url -OutFile $output

Write-Host "Cikartiliyor..." -ForegroundColor Yellow
Expand-Archive -Path $output -DestinationPath $extractPath -Force

Write-Host "ADB kuruldu!" -ForegroundColor Green
Write-Host "Konum: $extractPath\platform-tools" -ForegroundColor Cyan

# PATH'e ekle
$env:Path += ";$extractPath\platform-tools"

Write-Host ""
Write-Host "Test et:" -ForegroundColor Yellow
Write-Host "adb devices" -ForegroundColor White

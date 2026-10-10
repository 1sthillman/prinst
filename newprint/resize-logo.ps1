# Logo'yu Android icon boyutlarına resize et

Add-Type -AssemblyName System.Drawing

$sourcePath = "C:\printapp\newprint\asset\logo.png"
$sourceImage = [System.Drawing.Image]::FromFile($sourcePath)

# Android icon boyutları
$sizes = @{
    "mipmap-mdpi" = 48
    "mipmap-hdpi" = 72
    "mipmap-xhdpi" = 96
    "mipmap-xxhdpi" = 144
    "mipmap-xxxhdpi" = 192
}

foreach ($folder in $sizes.Keys) {
    $size = $sizes[$folder]
    $outputFolder = "C:\printapp\newprint\app\android\app\src\main\res\$folder"
    
    Write-Host "Creating ${size}x${size} icon for $folder..."
    
    # Yeni bitmap oluştur
    $newImage = New-Object System.Drawing.Bitmap($size, $size)
    $graphics = [System.Drawing.Graphics]::FromImage($newImage)
    
    # Yüksek kalite ayarları
    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    
    # Resize ve çiz
    $graphics.DrawImage($sourceImage, 0, 0, $size, $size)
    
    # Kaydet - ic_launcher.png
    $outputPath = Join-Path $outputFolder "ic_launcher.png"
    $newImage.Save($outputPath, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Host "  Saved: $outputPath"
    
    # ic_launcher_round.png için de aynısını kaydet
    $outputPathRound = Join-Path $outputFolder "ic_launcher_round.png"
    $newImage.Save($outputPathRound, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Host "  Saved: $outputPathRound"
    
    # ic_launcher_foreground.png için de aynısını kaydet
    $outputPathForeground = Join-Path $outputFolder "ic_launcher_foreground.png"
    $newImage.Save($outputPathForeground, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Host "  Saved: $outputPathForeground"
    
    # Temizle
    $graphics.Dispose()
    $newImage.Dispose()
}

$sourceImage.Dispose()

Write-Host ""
Write-Host "✅ Tüm icon'lar oluşturuldu!" -ForegroundColor Green

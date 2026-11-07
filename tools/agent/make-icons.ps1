# Regenerates the launcher icons from the web brand mark.
#
# The source of truth is the Next.js favicon set (apps/web/public/icons/icon-512.png): the dove
# carrying a heart envelope on the cream canvas. Resampling that one flattened master here means the
# Android icon cannot drift from the web mark; the vector `brand_glyph.xml` stays the in-app header
# glyph, where hairline strokes stay crisp at 30dp.
#
# The master is padded with cream, so the script first measures the glyph (every pixel that is not
# the cream background) and lays that box out on each canvas. Without the trim the bird floats in
# the middle of the adaptive circle and reads as a speck at launcher size.
#
# Outputs (all under app/src/main/res):
#   mipmap-<density>/ic_launcher.png             48dp square, legacy launchers (API 23-25)
#   mipmap-<density>/ic_launcher_round.png       48dp circle, legacy launchers that ask for roundIcon
#   mipmap-<density>/ic_launcher_foreground.png  108dp layer for the adaptive icon (API 26+)
# plus one contact sheet in tools/agent/out for eyeballing before install.

param(
    [string]$Source = (Join-Path $PSScriptRoot '..\..\..\LiLink-main\apps\web\public\icons\icon-512.png')
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$res = Join-Path $PSScriptRoot '..\..\app\src\main\res'
$out = Join-Path $PSScriptRoot 'out'
New-Item -ItemType Directory -Force -Path $out | Out-Null

if (-not (Test-Path $Source)) {
    throw "Source icon not found: $Source`nPass -Source <path to apps/web/public/icons/icon-512.png>."
}

$cream = [System.Drawing.Color]::FromArgb(255, 250, 249, 243)
$densities = [ordered]@{ mdpi = 1.0; hdpi = 1.5; xhdpi = 2.0; xxhdpi = 3.0; xxxhdpi = 4.0 }

$master = [System.Drawing.Image]::FromFile((Resolve-Path $Source))

# TileFlipXY makes the resampler mirror the edge pixels instead of reading past them, which is what
# leaves a 1px white halo along the top/left of a scaled image.
$attributes = New-Object System.Drawing.Imaging.ImageAttributes
$attributes.SetWrapMode([System.Drawing.Drawing2D.WrapMode]::TileFlipXY)

function Test-Cream([System.Drawing.Color]$pixel) {
    return ([math]::Abs($pixel.R - 250) -le 10 -and [math]::Abs($pixel.G - 249) -le 10 -and [math]::Abs($pixel.B - 243) -le 10)
}

function Get-GlyphBounds($bitmap) {
    $minX = $bitmap.Width; $minY = $bitmap.Height; $maxX = -1; $maxY = -1
    for ($y = 0; $y -lt $bitmap.Height; $y++) {
        for ($x = 0; $x -lt $bitmap.Width; $x++) {
            if (Test-Cream $bitmap.GetPixel($x, $y)) { continue }
            if ($x -lt $minX) { $minX = $x }
            if ($y -lt $minY) { $minY = $y }
            if ($x -gt $maxX) { $maxX = $x }
            if ($y -gt $maxY) { $maxY = $y }
        }
    }
    if ($maxX -lt 0) { throw 'The source image is entirely cream; nothing to crop.' }
    return @($minX, $minY, ($maxX - $minX + 1), ($maxY - $minY + 1))
}

$bounds = Get-GlyphBounds $master
$srcX = $bounds[0]; $srcY = $bounds[1]; $srcW = $bounds[2]; $srcH = $bounds[3]
$srcDiagonal = [math]::Sqrt($srcW * $srcW + $srcH * $srcH)
Write-Output "glyph box: ${srcW}x${srcH} at ($srcX,$srcY)"

function New-Canvas([int]$size) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceCopy
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    return @($bmp, $g)
}

# Draws just the glyph, scaled so its diagonal is `$diagonal` pixels and centred on the canvas.
function Draw-Glyph($g, [int]$canvas, [double]$diagonal) {
    $scale = $diagonal / $srcDiagonal
    $w = [int][math]::Round($srcW * $scale)
    $h = [int][math]::Round($srcH * $scale)
    $x = [int][math]::Round(($canvas - $w) / 2)
    $y = [int][math]::Round(($canvas - $h) / 2)
    $dest = New-Object System.Drawing.Rectangle($x, $y, $w, $h)
    $g.DrawImage(
        $master,
        $dest,
        $srcX, $srcY, $srcW, $srcH,
        [System.Drawing.GraphicsUnit]::Pixel,
        $attributes
    )
}

function Save-Png($bitmap, [string]$path) {
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $path) | Out-Null
    $bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
}

$previews = @()

foreach ($entry in $densities.GetEnumerator()) {
    $d = [double]$entry.Value
    $dir = Join-Path $res ("mipmap-" + $entry.Key)
    $square = [int][math]::Round(48 * $d)

    # Square legacy icon: cream field, glyph filling 74% of the width.
    $pair = New-Canvas $square
    $bmp = $pair[0]; $g = $pair[1]
    $g.Clear($cream)
    Draw-Glyph $g $square ($square * 0.96)
    $g.Dispose()
    Save-Png $bmp (Join-Path $dir 'ic_launcher.png')
    $previews += [pscustomobject]@{ Bitmap = $bmp; Name = $entry.Key }

    # Round legacy icon: same layout, clipped to a circle, transparent corners. The glyph diagonal
    # stays under the diameter so nothing touches the edge.
    $pair = New-Canvas $square
    $bmp = $pair[0]; $g = $pair[1]
    $clip = New-Object System.Drawing.Drawing2D.GraphicsPath
    $clip.AddEllipse(0, 0, $square, $square)
    $g.SetClip($clip)
    $g.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceOver
    $g.Clear([System.Drawing.Color]::Transparent)
    $brush = New-Object System.Drawing.SolidBrush($cream)
    $g.FillEllipse($brush, 0, 0, $square - 1, $square - 1)
    $brush.Dispose()
    Draw-Glyph $g $square ($square * 0.78)
    $g.Dispose()
    $clip.Dispose()
    Save-Png $bmp (Join-Path $dir 'ic_launcher_round.png')
    $bmp.Dispose()

    # Adaptive foreground: 108dp canvas. The mask keeps a 66dp circle, so the glyph diagonal is
    # capped at 62dp — large enough to read, small enough that no launcher clips it.
    $canvas = [int][math]::Round(108 * $d)
    $pair = New-Canvas $canvas
    $bmp = $pair[0]; $g = $pair[1]
    $g.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceOver
    $g.Clear($cream)
    Draw-Glyph $g $canvas (62 * $d)
    $g.Dispose()
    Save-Png $bmp (Join-Path $dir 'ic_launcher_foreground.png')
    if ($entry.Key -eq 'xxhdpi') {
        $previews += [pscustomobject]@{ Bitmap = $bmp; Name = 'foreground' }
    } else {
        $bmp.Dispose()
    }
}

$attributes.Dispose()
$master.Dispose()

# Contact sheet: every square icon side by side at its real pixel size on a mid-grey strip, so a
# transparent corner or a stray halo is obvious before anything is installed.
$gap = 12
$width = ($previews | ForEach-Object { $_.Bitmap.Width } | Measure-Object -Sum).Sum + $gap * ($previews.Count + 1)
$height = ($previews | ForEach-Object { $_.Bitmap.Height } | Measure-Object -Maximum).Maximum + $gap * 2
$sheet = New-Object System.Drawing.Bitmap($width, $height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$sg = [System.Drawing.Graphics]::FromImage($sheet)
$sg.Clear([System.Drawing.Color]::FromArgb(255, 120, 120, 120))
$sg.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$x = $gap
foreach ($item in $previews) {
    $sg.DrawImage($item.Bitmap, $x, $gap, $item.Bitmap.Width, $item.Bitmap.Height)
    $x += $item.Bitmap.Width + $gap
}
$sg.Dispose()
Save-Png $sheet (Join-Path $out 'icons.png')
$sheet.Dispose()

Write-Output "icons written to $res"
Write-Output "contact sheet: $(Join-Path $out 'icons.png')"

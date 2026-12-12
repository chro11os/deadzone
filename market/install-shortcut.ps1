# Draws the app icon and adds "Dead Zone Market" to the Start menu (searchable) and the desktop. Safe to run again.
Add-Type -AssemblyName System.Drawing
$dir = $PSScriptRoot

# Icon: gold "DZ" on a steel tile, like the lobby logo.
$bmp = New-Object System.Drawing.Bitmap 256, 256
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
$rect = New-Object System.Drawing.Rectangle 8, 8, 240, 240
$steel = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rect, ([System.Drawing.Color]::FromArgb(0x4C, 0x75, 0x9C)), ([System.Drawing.Color]::FromArgb(0x1B, 0x30, 0x47)), 90
$g.FillRectangle($steel, $rect)
$g.DrawRectangle((New-Object System.Drawing.Pen ([System.Drawing.Color]::Black), 8), $rect)
$g.DrawLine((New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(0x5B, 0x86, 0xAD)), 6), 14, 16, 242, 16)
$font = New-Object System.Drawing.Font 'Tahoma', 104, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$fmt = New-Object System.Drawing.StringFormat; $fmt.Alignment = 'Center'; $fmt.LineAlignment = 'Center'
$path = New-Object System.Drawing.Drawing2D.GraphicsPath
$path.AddString('DZ', $font.FontFamily, [int]$font.Style, $font.Size, (New-Object System.Drawing.RectangleF 0, 6, 256, 256), $fmt)
$g.DrawPath((New-Object System.Drawing.Pen ([System.Drawing.Color]::Black), 14), $path)
$g.FillPath((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(0xFF, 0xC2, 0x33))), $path)
$bmp.Save("$dir\icon.png", [System.Drawing.Imaging.ImageFormat]::Png)

# .ico holding the PNG as-is (Vista+ reads PNG icons).
$png = [IO.File]::ReadAllBytes("$dir\icon.png")
$ms = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter $ms
$w.Write([UInt16]0); $w.Write([UInt16]1); $w.Write([UInt16]1)
$w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]0); $w.Write([byte]0)
$w.Write([UInt16]1); $w.Write([UInt16]32); $w.Write([UInt32]$png.Length); $w.Write([UInt32]22)
$w.Write($png); $w.Flush()
[IO.File]::WriteAllBytes("$dir\icon.ico", $ms.ToArray())

$shell = New-Object -ComObject WScript.Shell
foreach ($folder in @([Environment]::GetFolderPath('Programs'), [Environment]::GetFolderPath('Desktop'))) {
  $lnk = $shell.CreateShortcut("$folder\Dead Zone Market.lnk")
  $lnk.TargetPath = "$env:WINDIR\System32\wscript.exe"
  $lnk.Arguments = "`"$dir\launch.vbs`""
  $lnk.WorkingDirectory = $dir
  $lnk.IconLocation = "$dir\icon.ico"
  $lnk.Description = 'Dead Zone shop, cases and stats'
  $lnk.Save()
  "Added $folder\Dead Zone Market.lnk"
}

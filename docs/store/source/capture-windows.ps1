# Run in Windows PowerShell with the packaged Vimivo app showing original demo content.
param([Parameter(Mandatory=$true)][ValidateSet('library','audio','video','queue','settings')][string]$Scene)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
if (-not ('VimivoCapture' -as [type])) {
    Add-Type @'
using System;
using System.Runtime.InteropServices;
public static class VimivoCapture {
    [StructLayout(LayoutKind.Sequential)] public struct Bounds { public int left, top, right, bottom; }
    [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr hwnd, out Bounds bounds);
    [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr hwnd, IntPtr dc, uint flags);
    [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr hwnd);
}
'@
}
$apps = @(Get-Process -Name Vimivo | Where-Object { $_.MainWindowHandle -ne 0 })
if ($apps.Count -ne 1) { throw 'Open exactly one Vimivo window.' }
$window = $apps[0].MainWindowHandle
$bounds = New-Object VimivoCapture+Bounds
if ([VimivoCapture]::IsIconic($window) -or ![VimivoCapture]::GetClientRect($window,[ref]$bounds)) {
    throw 'Restore the Vimivo window.'
}
if ($bounds.right -lt 1366 -or $bounds.bottom -lt 768) { throw 'Enlarge the Vimivo window to at least 1366 by 768.' }
$dest = Join-Path $PSScriptRoot "../windows/screen-$Scene.png"
if (Test-Path -LiteralPath $dest) { throw "Review existing $dest before replacing it." }
$bitmap = [Drawing.Bitmap]::new($bounds.right,$bounds.bottom,[Drawing.Imaging.PixelFormat]::Format24bppRgb)
try {
    $graphics = [Drawing.Graphics]::FromImage($bitmap)
    try {
        $dc = $graphics.GetHdc()
        try {
            if (![VimivoCapture]::PrintWindow($window,$dc,3)) { throw 'Capture failed. Use the Windows Snipping Tool.' }
        } finally { $graphics.ReleaseHdc($dc) }
    } finally { $graphics.Dispose() }
    $bitmap.Save($dest,[Drawing.Imaging.ImageFormat]::Png)
} finally { $bitmap.Dispose() }
Write-Output "Inspect $dest for blank GPU surfaces, private details and cropping before submission."

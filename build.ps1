Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force release | Out-Null
..\.venv\Scripts\python.exe -m PyInstaller --clean --noconfirm --onefile --windowed --add-data "sha256.js:." --add-data "tools.js:." --add-data "release/LanDrop-Android.apk:." --name LanDrop --icon app.ico --add-data "app.ico:." --add-data "ui.js:." --add-data "index.html:." --hidden-import pystray._win32 landrop.py

if($LASTEXITCODE -ne 0){throw 'Build error'}
Copy-Item dist\LanDrop.exe release\LanDrop-Windows.exe -Force
$lines = Get-ChildItem release\LanDrop-Android.apk, release\LanDrop-Windows.exe | ForEach-Object {
    $h = (Get-FileHash $_.FullName -Algorithm SHA256).Hash
    "$h  $($_.Name)"
}
$lines | Set-Content -Path release\SHA256.txt -Encoding ASCII

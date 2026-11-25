$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
if ($env:OS -ne "Windows_NT") { throw "Compila el ejecutable en Windows." }
if (-not (Test-Path ".venv\Scripts\python.exe")) {
    python -m venv .venv
    if ($LASTEXITCODE -ne 0) { throw "No se pudo crear el entorno." }
}
$python = ".venv\Scripts\python.exe"
& $python -m pip install -r requirements.txt
if ($LASTEXITCODE -ne 0) { throw "Falló instalar dependencias." }
$previousPlatform = $env:QT_QPA_PLATFORM
try {
    $env:QT_QPA_PLATFORM = "windows"
    & $python -m unittest discover -s tests -p "test_demo_*.py" -v
    if ($LASTEXITCODE -ne 0) { throw "Fallaron las pruebas demo." }
} finally {
    if ($null -eq $previousPlatform) { Remove-Item Env:QT_QPA_PLATFORM -ErrorAction SilentlyContinue }
    else { $env:QT_QPA_PLATFORM = $previousPlatform }
}
& $python -m PyInstaller --noconfirm --clean --onefile --noconsole --name "ABCell Pro Demo" --icon "ui/assets/abcell-pro.ico" --version-file "offline_demo/windows_version_info.txt" --hidden-import PySide6.QtSvg --add-data "ui/assets;ui/assets" main.py
if ($LASTEXITCODE -ne 0) { throw "Falló compilar la demo." }
Write-Host "Ejecutable: dist/ABCell Pro Demo.exe"

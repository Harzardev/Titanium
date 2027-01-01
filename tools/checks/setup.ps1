param([string]$Source = "$PSScriptRoot\..\..\26.4.1\src\main")
$ErrorActionPreference = 'Stop'
$tools = "$PSScriptRoot\setup"
$here = "$PSScriptRoot\..\..\work\checks\setup"
$java = 'C:\Program Files\Java\jdk-25.0.5.1\bin'
$game = "$env:APPDATA\ModrinthApp\meta\versions\26.4.1-0.20.1\26.4.1-0.20.1.jar"
if (Test-Path "$here\build") { Remove-Item "$here\build" -Recurse -Force }
New-Item -ItemType Directory -Force "$here\build\src\dev\titanium\ui", "$here\build\src\dev\titanium\setup", "$here\build\classes" | Out-Null
& "$java\java.exe" "$PSScriptRoot\intro\Split.java" "$tools\stubs.txt" "$here\build\src"
foreach ($name in 'Plain', 'Theme', 'TabButton', 'SettingRow', 'ActionRow', 'ToggleRow', 'Impact') { Copy-Item "$Source\java\dev\titanium\ui\$name.java" "$here\build\src\dev\titanium\ui" }
Copy-Item "$Source\java\dev\titanium\setup\SetupScreen.java" "$here\build\src\dev\titanium\setup"
Copy-Item "$tools\Draw.java" "$here\build\src\dev\titanium\ui"
$files = @(Get-ChildItem "$here\build\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$java\javac.exe" -nowarn -d "$here\build\classes" $files
if ($LASTEXITCODE -ne 0) { exit 1 }
& "$java\java.exe" '-Djava.awt.headless=true' -cp "$here\build\classes" dev.titanium.ui.Draw $game "$Source\resources\assets\titanium\lang\en_us.json" "$here\out"

param([string]$Source = "$PSScriptRoot\..\..\26.4.1\src\main", [string]$Name = "new", [string]$Mode = "at:0.4,0.9,1.5,2.2,2.9,3.2,3.7,4.4,5.5,7.1,7.4", [int]$Wide = 640, [int]$High = 400, [int]$Scale = 2, [switch]$Keep, [string]$Skip = "-1")
$ErrorActionPreference = 'Stop'
$tools = "$PSScriptRoot\intro"
$here = "$PSScriptRoot\..\..\work\checks\intro"
$java = 'C:\Program Files\Java\jdk-25.0.5.1\bin'
$joml = "$env:APPDATA\ModrinthApp\meta\libraries\org\joml\joml\1.10.9\joml-1.10.9.jar"
$game = "$env:APPDATA\ModrinthApp\meta\versions\26.4.1-0.20.1\26.4.1-0.20.1.jar"
$build = "$here\build-$Name"
if (-not $Keep) {
   if (Test-Path $build) { Remove-Item $build -Recurse -Force }
   New-Item -ItemType Directory -Force "$build\src", "$build\classes" | Out-Null
   $stubs = (Get-Content "$tools\stubs.txt" -Raw).Replace('ANODISED_HERE', '{0xFF3FA7F5, 0xFF7C6CF2, 0xFFC062D9, 0xFFF09A5B}')
   [IO.File]::WriteAllText("$build\stubs.txt", $stubs)
   & "$java\java.exe" "$tools\Split.java" "$build\stubs.txt" "$build\src"
   New-Item -ItemType Directory -Force "$build\src\dev\titanium\intro" | Out-Null
   Copy-Item "$Source\java\dev\titanium\intro\*.java" "$build\src\dev\titanium\intro" -Exclude 'Picture.java'
   $files = @(Get-ChildItem "$build\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName }) + "$tools\Show.java"
   & "$java\javac.exe" -nowarn -d "$build\classes" -cp $joml $files
   if ($LASTEXITCODE -ne 0) { exit 1 }
}
& "$java\java.exe" --sun-misc-unsafe-memory-access=allow -cp "$build\classes;$joml" Show $game "$Source\resources" "$here\out-$Name" $Wide $High $Scale $Mode $Skip

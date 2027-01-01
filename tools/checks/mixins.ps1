param([string]$Version, [string]$Instance, [string[]]$Modes = @("mixins"))
$titanium = Split-Path (Split-Path $PSScriptRoot)
$k = "$titanium\work\checks"
New-Item -ItemType Directory -Force $k | Out-Null
$j = Split-Path (Get-Item (Get-Command java).Source).FullName
$m = "$env:APPDATA\ModrinthApp\meta"
(Get-Process -Id $PID).PriorityClass = 'BelowNormal'
$v = Get-ChildItem "$m\versions" -Directory | Where-Object { $_.Name -like "$Version-*" } | Select-Object -First 1
$json = Get-Content "$($v.FullName)\$($v.Name).json" -Raw | ConvertFrom-Json
$libs = @()
foreach ($l in $json.libraries) {
   $p = $l.name -split ':'
   if ($p.Count -ge 3) {
      $f = "$m\libraries\$($p[0].Replace('.','\'))\$($p[1])\$($p[2])\$($p[1])-$($p[2])$(if ($p.Count -gt 3) { '-' + $p[3] }).jar"
      if (Test-Path $f) { $libs += $f }
   }
}
$libs = $libs | Sort-Object -Unique
$run = "$k\run-$Version"
New-Item -ItemType Directory -Force "$run\mods", "$k\classes-$Version" | Out-Null
Copy-Item "$titanium\work\$Version\titanium.jar" "$run\mods\titanium.jar" -Force
if (-not (Test-Path "$run\mods\fabric-api.jar")) { Copy-Item (Get-ChildItem "$env:APPDATA\ModrinthApp\profiles\$Instance\mods" -Filter 'fabric-api-*.jar' | Select-Object -First 1).FullName "$run\mods\fabric-api.jar" }
$cp = (@("$k\classes-$Version") + $libs) -join ';'
& "$j\javac.exe" -nowarn -d "$k\classes-$Version" -cp $cp "$PSScriptRoot\KnotCheck.java"
if ($LASTEXITCODE -ne 0) { exit 1 }
[IO.File]::WriteAllText("$k\cp-$Version.txt", "-cp `"$($cp.Replace('\','/'))`"")
Set-Location $run
foreach ($mode in $Modes) {
   $game = "$($v.FullName)\$($v.Name).jar".Replace('\', '/')
   cmd /c "`"$j\java.exe`" -Xmx1200M --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED -Dfabric.gameJarPath=`"$game`" -Dmixin.debug.export=true @$k\cp-$Version.txt KnotCheck $mode `"$run\mods\titanium.jar`" > `"$k\log-$Version-$mode.txt`" 2>&1"
   Select-String -Path "$k\log-$Version-$mode.txt" -Pattern 'RESULT|ahead in|Mixin apply|InvalidInjection|Exception' | Select-Object -First 25 | ForEach-Object { if ($_.Line.Length -gt 400) { $_.Line.Substring(0, 400) } else { $_.Line } }
}

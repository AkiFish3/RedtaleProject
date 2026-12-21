# Requires PowerShell 7+ (pwsh) or Windows PowerShell 5.1
# Run from the dev machine game root, e.g. E:\client\rt-test
# 1) put NeoForge 21.1.257 server installer at .\neoforge-21.1.257-installer.jar
# 2) put gradle-8.8-bin.zip at .\gradle-8.8-bin.zip
# 3) run: powershell -ExecutionPolicy Bypass -File .\bootstrap.ps1

$ErrorActionPreference = "Stop"
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$handoff = Join-Path $here "dev-handoff"

Write-Host "== 1. gradle 8.8 =="
if (-not (Test-Path (Join-Path $here "gradle-8.8\bin\gradle.bat"))) {
  Expand-Archive -Force (Join-Path $here "gradle-8.8-bin.zip") $here
}

Write-Host "== 2. NeoForge server libraries =="
$inst = Join-Path $here "neoforge-21.1.257-installer.jar"
if (-not (Test-Path $inst)) { throw "missing installer jar: $inst" }
& java -jar $inst --installServer

Write-Host "== 3. point gradle.properties at local libraries =="
$gp = Join-Path $here "..\..\RedtaleProject\gradle.properties"
if (Test-Path $gp) {
  (Get-Content $gp) -replace '^neoforge_libraries=.*', "neoforge_libraries=$(Join-Path $here 'libraries')" | Set-Content $gp
}

Write-Host "== 4. server-test config / world =="
Copy-Item -Recurse -Force (Join-Path $handoff "server-config\*") (Join-Path $here "config")
if (-not (Test-Path (Join-Path $here "world\level.dat"))) {
  Expand-Archive -Force (Join-Path $handoff "dev-world.zip") $here
}
Copy-Item -Force (Join-Path $handoff "server.properties.template") (Join-Path $here "server.properties")
Write-Host "!! set rcon.password in server.properties, then start: java -Xmx12G @user_jvm_args.txt -jar neoforge-21.1.257.jar nogui"

Write-Host "== 5. client mods =="
Copy-Item -Force (Join-Path $handoff "mods-client.txt") (Join-Path $here "mods-manifest.txt")
Write-Host "download client mods per dev-handoff/02-downloads.md, then place jars in .\mods"

Write-Host "DONE. See dev-handoff/README.md for full checklist."

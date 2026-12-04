@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -Command "$ErrorActionPreference='Stop'; $p=Join-Path (Get-Location) 'Nexus-FIT4-R2-1.21.11.jar'; $want='ec115155e7f09ab2341179dfae06dd7abb273623fc1108c4c1c5f8c6894db3b4'; if(Test-Path -LiteralPath $p){if((Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash -ieq $want){Write-Host 'Le JAR est deja present et verifie.';exit 0};throw 'Un autre fichier porte ce nom. Aucun fichier ecrase.'}; $t=Join-Path (Get-Location) ([guid]::NewGuid().ToString()+'.tmp'); try{$o=[IO.File]::Open($t,'CreateNew','Write'); try{foreach($n in '01','02','03','04'){$i=[IO.File]::OpenRead((Join-Path (Get-Location) ('paquet/Nexus.part'+$n)));try{$i.CopyTo($o)}finally{$i.Dispose()}}}finally{$o.Dispose()}; if((Get-FileHash -LiteralPath $t -Algorithm SHA256).Hash -ine $want){throw 'Empreinte incorrecte. Aucun JAR installe.'};[IO.File]::Move($t,$p);Write-Host ('JAR verifie : '+$p)}finally{if([IO.File]::Exists($t)){[IO.File]::Delete($t)}}"
if errorlevel 1 (echo ECHEC. & pause & exit /b 1)
pause

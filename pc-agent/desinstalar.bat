@echo off
net session >nul 2>&1 || (echo Ejecuta este archivo como Administrador & pause & exit /b 1)
schtasks /End /TN "PCRemote" >nul 2>&1
schtasks /Delete /TN "PCRemote" /F >nul 2>&1
netsh advfirewall firewall delete rule name="PC Remote" >nul 2>&1
taskkill /F /FI "WINDOWTITLE eq PC Remote*" >nul 2>&1
rmdir /S /Q "%ProgramData%\PCRemote"
echo PC Remote desinstalado.
pause

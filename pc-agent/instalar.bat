@echo off
:: Ejecutar como Administrador (clic derecho > Ejecutar como administrador)
net session >nul 2>&1 || (echo Ejecuta este archivo como Administrador & pause & exit /b 1)

set DEST=%ProgramData%\PCRemote
mkdir "%DEST%" 2>nul
copy /Y "%~dp0pcremote-agent.ps1" "%DEST%\" >nul

:: Regla de firewall (solo redes privadas)
netsh advfirewall firewall delete rule name="PC Remote" >nul 2>&1
netsh advfirewall firewall add rule name="PC Remote" dir=in action=allow protocol=TCP localport=8765 profile=private >nul

:: Tarea que arranca el agente al iniciar sesion, oculto y con privilegios altos
schtasks /Delete /TN "PCRemote" /F >nul 2>&1
schtasks /Create /TN "PCRemote" /SC ONLOGON /RL HIGHEST /F /TR "powershell.exe -NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File \"%DEST%\pcremote-agent.ps1\"" >nul
schtasks /Run /TN "PCRemote" >nul

timeout /t 3 >nul
echo.
echo ===== PC Remote instalado =====
echo Clave para la app:
type "%DEST%\token.txt"
echo.
echo.
echo IP de este PC:
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /C:"IPv4"') do echo   %%a
echo.
echo MAC (para Wake-on-LAN, opcional):
getmac /v /fo list | findstr /C:"Nombre de conexi" /C:"Connection Name" /C:"Direcci" /C:"Physical"
echo.
pause

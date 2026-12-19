@ECHO OFF
@TITLE Galaxy Kernel Converter
SET "PS=powershell.exe"
WHERE pwsh.exe >NUL 2>NUL
IF NOT ERRORLEVEL 1 SET "PS=pwsh.exe"
%PS% -NoProfile -ExecutionPolicy Bypass -File "%~dp0Convert-GalaxyKernel.ps1" %*
IF ERRORLEVEL 1 pause

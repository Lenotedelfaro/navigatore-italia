@echo off
rem Comando unico per Windows: doppio clic su questo file, oppure dal Prompt dei comandi
chcp 65001 <nul >nul
cd /d "%~dp0"
set "PY="
py -3 -c "import sys; sys.exit(sys.version_info < (3, 9))" <nul >nul 2>nul && set "PY=py -3"
if not defined PY python -c "import sys; sys.exit(sys.version_info < (3, 9))" <nul >nul 2>nul && set "PY=python"
if not defined PY if exist "%LOCALAPPDATA%\Programs\Python\Python312\python.exe" set PY="%LOCALAPPDATA%\Programs\Python\Python312\python.exe"
if defined PY goto via
echo Manca Python, che serve una volta sola. Lo installo da Microsoft winget.
pause
winget install -e --id Python.Python.3.12 --scope user
if exist "%LOCALAPPDATA%\Programs\Python\Python312\python.exe" (set PY="%LOCALAPPDATA%\Programs\Python\Python312\python.exe") else (
  echo Non ci sono riuscito. Installa Python da https://www.python.org/downloads/ e riavvia questo file.
  pause
  exit /b 1
)
:via
%PY% -X utf8 compila.py %*
set ESITO=%ERRORLEVEL%
if "%PARTIORA_SENZA_PAUSA%"=="" pause
exit /b %ESITO%

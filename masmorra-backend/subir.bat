@echo off
REM Sobe o Masmorra PDV local: Postgres + schema (Flyway) + API + painel. Precisa do Docker Desktop aberto.
REM Os tres repositorios precisam estar lado a lado: masmorra-schema, masmorra-backend, masmorra-frontend.
cd /d "%~dp0"
echo.
echo  Subindo o Masmorra (banco, schema, API e painel)...
echo  A primeira vez demora alguns minutos (baixa as imagens e as dependencias).
echo.
docker compose -f docker-compose.dev.yml up -d --build
if errorlevel 1 (
  echo.
  echo  Falhou ao subir. Confira se o Docker Desktop esta aberto e veja as mensagens acima.
  pause
  exit /b 1
)
echo.
echo  Esperando a API responder...
set /a tentativas=0
:espera
timeout /t 3 /nobreak >nul
curl -s -f -o nul http://localhost:8085/api/actuator/health && goto pronto
set /a tentativas+=1
if %tentativas% lss 60 goto espera
echo.
echo  A API nao respondeu em 3 minutos. Log do backend:
docker logs --tail 80 masmorra-backend
pause
exit /b 1
:pronto
start "" http://localhost:8082
REM endereco deste PC na rede (Wi-Fi/cabo com gateway), para abrir o painel no celular
set IPLOCAL=
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "(Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -ne $null -and $_.NetAdapter.Status -eq 'Up' } | Select-Object -First 1).IPv4Address.IPAddress"`) do set IPLOCAL=%%i
echo.
echo  Pronto!  Painel: http://localhost:8082   Login: admin / masmorra   (garcom / garcom)
if defined IPLOCAL (
  echo.
  echo  No celular, conectado no MESMO Wi-Fi deste PC, abra:  http://%IPLOCAL%:8082
  echo  Se nao abrir, o Windows pode estar bloqueando: deixe a rede como "Particular"
  echo  ou libere o Docker Desktop no Firewall do Windows.
)
echo  API: http://localhost:8085/api/swagger-ui.html
echo  Para parar: parar.bat
echo.
pause

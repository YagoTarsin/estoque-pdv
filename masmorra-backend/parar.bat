@echo off
REM Para os containers do Masmorra (os dados do banco ficam guardados no volume).
cd /d "%~dp0"
docker compose -f docker-compose.dev.yml down
pause

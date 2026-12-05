@echo off
REM Agente de impressão do Masmorra (precisa do Java 17+ no PATH). Deixe esta janela aberta.
cd /d "%~dp0"
if not exist agente.properties copy agente.properties.exemplo agente.properties >nul
java Agente.java agente.properties
pause

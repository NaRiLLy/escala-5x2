@echo off
rem Gera o programa "Escala 5x2.exe" neste computador.
rem Precisa do Java 21 (JDK) instalado, por exemplo o Temurin 21 de adoptium.net.
setlocal
cd /d "%~dp0"

call mvnw.cmd -B package
if errorlevel 1 goto erro

if exist "target\programa" rmdir /s /q "target\programa"
jpackage --type app-image --name "Escala 5x2" --input target\app --main-jar escala-5x2.jar --main-class escala.Inicio --icon empacotamento\icone.ico --app-version 1.0.0 --vendor "Escala 5x2" --description "Escala de folgas 5x2 do mercado" --java-options "-Dfile.encoding=UTF-8" --dest target\programa
if errorlevel 1 goto erro

echo.
echo Pronto: target\programa\Escala 5x2\Escala 5x2.exe
explorer "target\programa\Escala 5x2"
goto :eof

:erro
echo.
echo Algo deu errado. Confira se o Java 21 (JDK) esta instalado e tente de novo.
pause
exit /b 1

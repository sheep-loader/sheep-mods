@echo off
rem Offline character-set / glyph-coverage scan. Run with --help for all options.
setlocal
set "HERE=%~dp0.."
set "JAR=%HERE%\..\release\sheep-fontfix-0.1.0.jar"
if not exist "%JAR%" set "JAR=%HERE%\target\sheep-fontfix-0.1.0.jar"
if not exist "%JAR%" (
  echo sheep-fontfix jar not built yet; run scripts\build.sh or mvn package first
  exit /b 1
)
java -jar "%JAR%" scan %*

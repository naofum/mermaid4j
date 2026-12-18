@echo off
setlocal EnableExtensions

set "ROOT=%~dp0"
set "CLI_DIR=%ROOT%mermaid4j-cli\target"
set "CORE_DIR=%ROOT%mermaid4j-core\target"

set "CLI_JAR="
for /f "delims=" %%F in ('dir /b /a-d /o-d "%CLI_DIR%\mermaid4j-cli-*.jar" 2^>nul ^| findstr /v /i /c:"-sources.jar" /c:"-javadoc.jar"') do (
    if not defined CLI_JAR set "CLI_JAR=%CLI_DIR%\%%F"
)

set "CORE_JAR="
for /f "delims=" %%F in ('dir /b /a-d /o-d "%CORE_DIR%\mermaid4j-core-*.jar" 2^>nul ^| findstr /v /i /c:"-sources.jar" /c:"-javadoc.jar"') do (
    if not defined CORE_JAR set "CORE_JAR=%CORE_DIR%\%%F"
)

if not defined CLI_JAR goto :missing
if not defined CORE_JAR goto :missing

set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -Djava.awt.headless=true -cp "%CLI_JAR%;%CORE_JAR%" io.github.naofum.mermaid4j.cli.Main %*
exit /b %ERRORLEVEL%

:missing
echo error: mermaid4j jars were not found under mermaid4j-cli\target and mermaid4j-core\target. 1>&2
echo Build first: .\mvnw.cmd -q -pl mermaid4j-cli -am -DskipTests package 1>&2
exit /b 1

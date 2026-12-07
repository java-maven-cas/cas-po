@echo off
setlocal

rem ====================================================================
rem  Runs PurchaseOrderVEHApp (JavaFX test launcher) from the cas-po jar.
rem  Dependencies come from Maven, so there is no libs folder to keep.
rem ====================================================================

rem --------------------------------------------------------------------
rem  >>> CHANGE THE PATHS HERE <<<
rem --------------------------------------------------------------------

rem 1) JDK folder (Java 8 with JavaFX). Not the "bin" folder, the JDK root.
rem    Example: C:\Program Files\Java\jdk1.8.0_381
set "JAVA_HOME=C:\Program Files\Java\jdk-1.8"

rem 2) cas-po project folder (the folder that contains pom.xml and "target").
rem    Example: D:\GITHUB PROJECTS\cas-po
set "PROJECT=D:\GITHUB PROJECTS\cas-po"

rem 3) Main class to run. Change only to launch another screen/app.
set "MAIN_CLASS=ph.com.guanzongroup.cas.po.ui.PurchaseOrderVEHSPApp"

rem --------------------------------------------------------------------
rem  CHANGE THIS PATH where to save the files
rem  This batch file does not set the save folder. The app sets it itself in
rem  PurchaseOrderVEHApp.java, main(): lsConfig = "D:/GGC_Maven_Systems" (config, reports)
rem  and lsTemp = "D:/temp" (PDF export / email attachments). Edit those two
rem  lines in the .java file, then rebuild, to save the files somewhere else.
rem --------------------------------------------------------------------
rem  Nothing below needs to be changed.
rem --------------------------------------------------------------------

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] java.exe not found in "%JAVA_HOME%\bin"
    echo         Fix JAVA_HOME at the top of this file.
    goto :fail
)
if not exist "%PROJECT%\target" (
    echo [ERROR] "%PROJECT%\target" not found.
    echo         Fix PROJECT at the top of this file, or run "mvn clean install -DskipTests" in cas-po first.
    goto :fail
)

cd /d "%PROJECT%"

rem Build the dependency classpath once (delete target\cp.txt to rebuild it)
if not exist "target\cp.txt" (
    echo Building the dependency classpath...
    call mvn -o -q dependency:build-classpath -Dmdep.outputFile=target\cp.txt
    if errorlevel 1 (
        echo [ERROR] Could not build the classpath. Try again without -o if a jar is missing.
        goto :fail
    )
)

set "DEPS="
for /f "usebackq delims=" %%i in ("target\cp.txt") do set "DEPS=%%i"

"%JAVA_HOME%\bin\java.exe" -cp "target\classes;target\*;%DEPS%" %MAIN_CLASS% %*
if errorlevel 1 goto :fail
goto :end

:fail
pause

:end
endlocal

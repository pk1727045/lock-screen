@echo off
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\ensure_keystore.ps1
if errorlevel 1 exit /b 1
if defined JAVA_HOME (set "JAVA=%JAVA_HOME%in\java.exe") else (set "JAVA=java.exe")
"%JAVA%" %JAVA_OPTS% -classpath "%~dp0gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*

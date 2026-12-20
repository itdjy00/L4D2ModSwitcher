@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul

rem 定位 jpackage（优先 JAVA_HOME，其次 PATH）
set "JPACKAGE="
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\jpackage.exe" set "JPACKAGE=%JAVA_HOME%\bin\jpackage.exe"
)
if not defined JPACKAGE (
    for /f "delims=" %%i in ('where jpackage 2^>nul') do (
        if not defined JPACKAGE set "JPACKAGE=%%i"
    )
)
if not defined JPACKAGE (
    echo 未找到 jpackage，请安装 JDK 16+ 或设置 JAVA_HOME。
    exit /b 1
)

call mvn clean package || exit /b 1

rem 把 fat jar 单独放到干净目录，避免 target 下 original-*.jar 干扰
if exist target\pkg rmdir /s /q target\pkg
mkdir target\pkg
copy /y target\L4D2ModSwitcher.jar target\pkg\ >nul

if exist dist rmdir /s /q dist
"%JPACKAGE%" ^
  --type app-image ^
  --name L4D2ModSwitcher ^
  --input target\pkg ^
  --main-jar L4D2ModSwitcher.jar ^
  --main-class com.l4d2.modswitcher.Main ^
  --java-options "-Dfile.encoding=UTF-8" ^
  --dest dist ^
  --app-version 1.0.0

if errorlevel 1 exit /b 1

echo.
echo 打包完成：dist\L4D2ModSwitcher\L4D2ModSwitcher.exe
echo 把整个 dist\L4D2ModSwitcher 文件夹压缩成 zip 即可分发。

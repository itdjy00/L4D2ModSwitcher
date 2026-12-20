@echo off
rem L4D2 Mod Switcher - Steam launch wrapper
setlocal
set "SELF=%~dp0"
java -jar "%SELF%L4D2ModSwitcher.jar" %*
endlocal

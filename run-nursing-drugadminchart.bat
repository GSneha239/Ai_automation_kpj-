@echo off
rem ============================================================================
rem  Nursing Station > Drug Admin Chart  (READ-ONLY; nothing is administered or saved)
rem    Report -> test-output\reports\NursingStation_DrugAdminChart.html
rem  Optional before running: set DAC_STATION=<nursing station>  and  set DAC_MRN=<test patient MRN>
rem  Credentials: DEVHIS_USER / DEVHIS_PASS, or typed here when asked. Never written to a file.
rem ============================================================================
cd /d "%~dp0"
if not exist test-output mkdir test-output
rem This run always targets devhis, even if DEVHIS_URL is set to another site. setlocal keeps your own setting unchanged.
setlocal
set "DEVHIS_URL=https://devhis.sancyberhad.com"

if "%DEVHIS_USER%"=="" for /f "usebackq delims=" %%U in (`powershell -NoProfile -Command "Read-Host 'DevHIS login name'"`) do set "DEVHIS_USER=%%U"
if "%DEVHIS_PASS%"=="" for /f "usebackq delims=" %%P in (`powershell -NoProfile -Command "$s=Read-Host 'DevHIS password' -AsSecureString; [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))"`) do set "DEVHIS_PASS=%%P"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds

echo Compiling ...
echo START %DATE% %TIME% > test-output\nursing-drugadminchart-compile.log
call mvn clean test-compile -DskipTests >> test-output\nursing-drugadminchart-compile.log 2>&1
set "CRC=%ERRORLEVEL%"
echo EXIT=%CRC% END %DATE% %TIME% >> test-output\nursing-drugadminchart-compile.log
if not "%CRC%"=="0" (
  echo COMPILE FAILED - see test-output\nursing-drugadminchart-compile.log
  pause
  exit /b %CRC%
)

echo Running the Drug Admin Chart test against %DEVHIS_URL% ...
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\nursing-drugadminchart-run.log
call mvn test "-Dtest=DrugAdminChartTest" -Ddevhis.postrun=off >> test-output\nursing-drugadminchart-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\nursing-drugadminchart-run.log
echo.
echo Report: %CD%\test-output\reports\NursingStation_DrugAdminChart.html
echo Log   : %CD%\test-output\nursing-drugadminchart-run.log
echo Done (exit %RC%). You can close this window.
pause
exit /b %RC%

:nocreds
echo DEVHIS_USER / DEVHIS_PASS not supplied. Nothing was run.
pause
exit /b 1

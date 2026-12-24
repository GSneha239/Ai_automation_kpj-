@echo off
rem ============================================================================
rem  System Configuration > Listing Screen Defaults, Linen Item Master only  (READ-ONLY; nothing is saved)
rem    1) mvn clean test-compile -DskipTests   -> test-output\sysconfig-listingscreendefaults-compile.log
rem    2) mvn test -Dtest=...ListingScreenDefaultsTest -> test-output\sysconfig-listingscreendefaults-run.log
rem    Report -> test-output\reports\SystemConfiguration_ListingScreenDefaults.html
rem
rem  Credentials: uses DEVHIS_USER / DEVHIS_PASS if already set. If not, asks for them here
rem  (the password is typed hidden via PowerShell Read-Host -AsSecureString). They are kept only for
rem  this window and are never written to a file. DEVHIS_URL is fixed to devhis for this run.
rem  Post-run self-healing is switched off (-Ddevhis.postrun=off) so no script is auto-edited.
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
echo START %DATE% %TIME% > test-output\sysconfig-listingscreendefaults-compile.log
call mvn clean test-compile -DskipTests >> test-output\sysconfig-listingscreendefaults-compile.log 2>&1
set "CRC=%ERRORLEVEL%"
echo EXIT=%CRC% END %DATE% %TIME% >> test-output\sysconfig-listingscreendefaults-compile.log
if not "%CRC%"=="0" (
  echo COMPILE FAILED - see test-output\sysconfig-listingscreendefaults-compile.log
  pause
  exit /b %CRC%
)

echo Running the Listing Screen Defaults test against %DEVHIS_URL% ...
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\sysconfig-listingscreendefaults-run.log
call mvn test "-Dtest=ListingScreenDefaultsTest" -Ddevhis.postrun=off >> test-output\sysconfig-listingscreendefaults-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\sysconfig-listingscreendefaults-run.log
echo.
echo Report: %CD%\test-output\reports\SystemConfiguration_ListingScreenDefaults.html
echo Log   : %CD%\test-output\sysconfig-listingscreendefaults-run.log
echo Done (exit %RC%). You can close this window.
pause
exit /b %RC%

:nocreds
echo DEVHIS_USER / DEVHIS_PASS not supplied. Nothing was run.
pause
exit /b 1

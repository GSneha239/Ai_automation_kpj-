@echo off
rem   WRITES one real unit conversion on Application Configuration > General > MIMS Unit Mapper.
rem   Logs in automatically with the configured account.
rem   Console log -> test-output\appconfig-general-mimsunitmapper-run.log
rem   Report      -> test-output\reports\ApplicationConfig_General_MimsUnitMapper.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\appconfig-general-mimsunitmapper-run.log
call mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.General_page.MimsUnitMapper" -Ddevhis.postrun=off >> test-output\appconfig-general-mimsunitmapper-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\appconfig-general-mimsunitmapper-run.log
echo Report: %CD%\test-output\reports\ApplicationConfig_General_MimsUnitMapper.html
echo Log   : %CD%\test-output\appconfig-general-mimsunitmapper-run.log
exit /b %RC%

@echo off
rem Runs ONLY the Histo Result Entry test. It SAVES a real result and moves one order from Level One to Level Two.
rem Report -> test-output\reports\Investigation_Lab_HistoPathology_ResultEntry.html
rem Log    -> test-output\histo-resultentry-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
rem Each step (number, PASS/FAIL) is shown here as it runs; the full Maven output goes to the log.
powershell -NoProfile -Command "cmd /c 'mvn test -Dtest=com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page.HistoResultEntry -Ddevhis.postrun=off 2>&1' | Tee-Object -FilePath test-output\histo-resultentry-run.log | Where-Object { $_ -match '\[(PASS|FAIL|MANUAL) *\]|LOG IN|Tests run:|COMPILATION ERROR|BUILD FAILURE' }; exit $LASTEXITCODE"
set "RC=%ERRORLEVEL%"
echo EXIT=%RC%
echo Report: %CD%\test-output\reports\Investigation_Lab_HistoPathology_ResultEntry.html
exit /b %RC%

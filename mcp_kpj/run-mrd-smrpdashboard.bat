@echo off
rem Runs ONLY the MRD SMRP Dashboard test. It CREATES REAL Pending records; nothing is submitted to SMRP.
rem Report -> test-output\reports\MRD_SMRP_Dashboard.html
rem Log    -> test-output\smrpdashboard-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
rem Each step (number, PASS/FAIL) is shown here as it runs; the full Maven output goes to the log.
powershell -NoProfile -Command "cmd /c 'mvn test -Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.SmrpDashboard -Ddevhis.postrun=off 2>&1' | Tee-Object -FilePath test-output\smrpdashboard-run.log | Where-Object { $_ -match '\[(PASS|FAIL|MANUAL) *\]|Tests run:|COMPILATION ERROR|BUILD FAILURE' }; exit $LASTEXITCODE"
set "RC=%ERRORLEVEL%"
echo EXIT=%RC%
echo Report: %CD%\test-output\reports\MRD_SMRP_Dashboard.html
exit /b %RC%

@echo off
echo ====================================
echo TCP GBN Protocol Test Suite
echo ====================================

REM Clean up any existing processes first
echo Cleaning up existing processes...
taskkill /f /im java.exe >nul 2>&1
timeout /t 2 /nobreak >nul

echo.
echo Select test scenario:
echo 1. Checksum Errors (eFlag=1)
echo 2. Packet Loss (eFlag=2)
echo 3. Delay (eFlag=4)
echo 4. Full Difficulty (eFlag=7)
echo 5. Quick test with cumulative ACK (limited packets)
echo.

set /p choice="Enter your choice (1-5): "

if "%choice%"=="1" goto checksum_test
if "%choice%"=="2" goto loss_test
if "%choice%"=="3" goto delay_test
if "%choice%"=="4" goto full_test
if "%choice%"=="5" goto quick_test
goto end

:checksum_test
echo Running Checksum Error Test (eFlag=1)...
call :run_single_test 1
goto end

:loss_test
echo Running Packet Loss Test (eFlag=2)...
call :run_single_test 2
goto end

:delay_test
echo Running Delay Test (eFlag=4)...
call :run_single_test 4
goto end

:full_test
echo Running Full Difficulty Test (eFlag=7)...
call :run_single_test 7
goto end

:quick_test
echo Running Quick Test with limited packets...
echo Setting limited packet mode...
java -cp "target\classes;lib\TCP_TestSys_Linux.jar" -Dtcp.quick.test=true com.ouc.tcp.test.TestRun 7
goto end

:run_single_test
set FLAG=%1

REM Clean up any existing processes
taskkill /f /im java.exe >nul 2>&1
timeout /t 2 /nobreak >nul

echo Starting test with eFlag=%FLAG%...
start /B java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun %FLAG%
timeout /t 3 /nobreak >nul

echo Sending Enter key to start transmission...
powershell -Command "$wshell = New-Object -ComObject wscript.shell; $wshell.SendKeys('{ENTER}')"

echo Test running... Press Ctrl+C to stop and check results.
echo.
echo Waiting for completion...
timeout /t 12 /nobreak >nul

REM Force cleanup
taskkill /f /im java.exe >nul 2>&1
echo Test completed. Check Log.txt and terminal output for results.
goto :eof

:end
echo.
echo ====================================
echo Test completed. Check results above.
echo ====================================

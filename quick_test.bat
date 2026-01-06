@echo off
echo ========================================
echo TCP GBN Protocol Test Suite
echo ========================================

echo.
echo [Phase 1] Testing eFlag=0 (No errors)
echo Press Enter to start transmission, then wait for completion...
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
timeout /t 2 >nul

echo.
echo [Phase 2] Testing eFlag=1 (Data corruption)
echo Press Enter to start transmission, then wait for completion...
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
timeout /t 2 >nul

echo.
echo [Phase 3] Testing eFlag=2 (Packet loss)
echo Press Enter to start transmission, then wait for completion...
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
timeout /t 2 >nul

echo.
echo [Phase 4] Testing eFlag=4 (Delay)
echo Press Enter to start transmission, then wait for completion...
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
timeout /t 2 >nul

echo.
echo [Phase 5] Testing eFlag=7 (All errors)
echo Press Enter to start transmission, then wait for completion...
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
timeout /t 2 >nul

echo.
echo ========================================
echo Test completed! Check Log.txt for results
echo ========================================
pause

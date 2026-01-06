@echo off
echo Starting TCP Test with eFlag=%1
echo. | java -cp "target\classes;lib\TCP_TestSys_Linux.jar" com.ouc.tcp.test.TestRun
echo Test completed
pause

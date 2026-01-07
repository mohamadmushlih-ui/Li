# TCP GBN Protocol Automated Test Script
# This script will test different eFlag values automatically

function Test-TCPProtocol {
    param([int]$eFlag, [string]$description)

    Write-Host "==========================================" -ForegroundColor Cyan
    Write-Host "Testing eFlag=$eFlag : $description" -ForegroundColor Yellow
    Write-Host "==========================================" -ForegroundColor Cyan

    # Modify eFlag in TCP_Sender.java
    $content = Get-Content "src\com\ouc\tcp\test\TCP_Sender.java" -Raw
    $newContent = $content -replace 'tcpH\.setTh_eflag\((byte)\d+\);', "tcpH.setTh_eflag((byte)$eFlag);"
    $newContent | Set-Content "src\com\ouc\tcp\test\TCP_Sender.java"

    Write-Host "Modified eFlag to $eFlag" -ForegroundColor Green

    # Compile
    Write-Host "Compiling..." -ForegroundColor Gray
    & "C:\Users\17444\.jdks\ms-17.0.17\bin\javac.exe" -encoding UTF-8 -cp "lib\TCP_TestSys_Linux.jar" -d target\classes src\com\ouc\tcp\test\*.java 2>$null
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Compilation successful" -ForegroundColor Green
    } else {
        Write-Host "Compilation failed" -ForegroundColor Red
        return
    }

    # Run test (with timeout to prevent hanging)
    Write-Host "Running test (timeout in 30 seconds)..." -ForegroundColor Gray

    $job = Start-Job -ScriptBlock {
        param($classPath, $javaPath)
        try {
            # Send Enter key after 2 seconds
            Start-Job -ScriptBlock { Start-Sleep 2; $wshell = New-Object -ComObject wscript.shell; $wshell.SendKeys("{ENTER}") } | Out-Null
            & $javaPath -cp $classPath com.ouc.tcp.test.TestRun 2>&1 | Select-Object -First 50
        } catch {
            "Test completed or timed out"
        }
    } -ArgumentList "target\classes;lib\TCP_TestSys_Linux.jar", "C:\Users\17444\.jdks\ms-17.0.17\bin\java.exe"

    # Wait for job to complete or timeout
    $job | Wait-Job -Timeout 30 | Out-Null

    if ($job.State -eq "Running") {
        $job | Stop-Job
        Write-Host "Test timed out (30s)" -ForegroundColor Yellow
    } else {
        $result = $job | Receive-Job
        Write-Host "Test output:" -ForegroundColor Gray
        $result | ForEach-Object { Write-Host "  $_" -ForegroundColor White }
    }

    $job | Remove-Job

    # Clean up any remaining Java processes
    Get-Process java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue

    Start-Sleep 2
}

# Test configurations
$tests = @(
    @{EFlag=0; Description="No errors - Basic transmission"},
    @{EFlag=1; Description="Data corruption - Checksum test"},
    @{EFlag=2; Description="Packet loss - Timeout retransmission"},
    @{EFlag=4; Description="Delay - Timer robustness"},
    @{EFlag=7; Description="All errors - Full GBN protocol test"}
)

Write-Host "TCP GBN Protocol Automated Test Suite" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""

foreach ($test in $tests) {
    Test-TCPProtocol -eFlag $test.EFlag -description $test.Description
}

Write-Host ""
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "All tests completed!" -ForegroundColor Green
Write-Host "Check Log.txt for detailed results" -ForegroundColor Green
Write-Host "==========================================" -ForegroundColor Cyan

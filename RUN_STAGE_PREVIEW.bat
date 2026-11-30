@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>&1
if errorlevel 1 (
    echo ERROR: Java Development Kit not found. Install JDK 21 or newer and check PATH.
    pause
    exit /b 1
)
where java >nul 2>&1
if errorlevel 1 (
    echo ERROR: Java runtime not found. Check your JDK PATH.
    pause
    exit /b 1
)

if not exist "out" mkdir "out"
echo Compiling JavaJolt preview...
javac -encoding UTF-8 -d out -sourcepath src src\edu\batstateu\javajolt\preview\StagePreview.java
if errorlevel 1 (
    echo.
    echo Compilation failed. See errors above.
    pause
    exit /b 1
)

echo Starting JavaJolt demo preview - all difficulties, all power-ups...
echo Preview progress is isolated from normal saves.
java -cp "out;src" edu.batstateu.javajolt.preview.StagePreview all --xp=1000
if errorlevel 1 (
    echo.
    echo JavaJolt preview exited with an error. See the message above.
    pause
    exit /b 1
)
exit /b 0

@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>&1
if errorlevel 1 (
    echo ERROR: JDK 21 or newer is required.
    pause
    exit /b 1
)

if not exist out mkdir out
echo Compiling JavaJolt and its tests...
javac -encoding UTF-8 -d out -sourcepath src src\edu\batstateu\javajolt\GameApplication.java src\edu\batstateu\javajolt\preview\MechanicsCheck.java tests\ProgressConsistencyCheck.java tests\ContentCoverageCheck.java tests\TutorialLogicCheck.java tests\JoltSoundRulesCheck.java tests\SwingTimerFlowCheck.java tests\SwingNavigationSmokeCheck.java tests\EnemyArtworkIntegrationCheck.java tests\AchievementBadgeIntegrationCheck.java tests\SettingsIntegrationCheck.java tests\IsolatedPreferencesFactory.java tests\MusicIntegrationCheck.java tests\MusicNavigationCheck.java tests\DashboardRefinementCheck.java tests\CountdownSoundCheck.java tests\JingleDuckingCheck.java tests\QuizLayoutCheck.java tests\QuizStagePreviewCheck.java tests\JavaCodeEditorCheck.java tests\JavaCodeEditorGuiCheck.java tests\ApplicationIconCheck.java
if errorlevel 1 goto failed

echo.
echo ==== Gameplay and saving ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out ProgressConsistencyCheck
if errorlevel 1 goto failed

echo.
echo ==== Question bank and lessons ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out ContentCoverageCheck
if errorlevel 1 goto failed

echo.
echo ==== Game mechanics ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out edu.batstateu.javajolt.preview.MechanicsCheck
if errorlevel 1 goto failed

echo.
echo ==== Tutorial logic ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out TutorialLogicCheck
if errorlevel 1 goto failed

echo.
echo ==== Jolt sound rules ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out JoltSoundRulesCheck
if errorlevel 1 goto failed

echo.
echo ==== Swing navigation ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out SwingNavigationSmokeCheck
if errorlevel 1 goto failed

echo.
echo ==== Swing timer, power-ups, and feedback ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out SwingTimerFlowCheck
if errorlevel 1 goto failed

echo.
echo ==== Enemy artwork integration ==== 
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out EnemyArtworkIntegrationCheck
if errorlevel 1 goto failed

echo.
echo ==== Achievement badge integration ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out AchievementBadgeIntegrationCheck
if errorlevel 1 goto failed

echo.
echo ==== Settings integration ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out SettingsIntegrationCheck
if errorlevel 1 goto failed

echo.
echo ==== Music lifecycle and assets ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out edu.batstateu.javajolt.ui.swing.MusicIntegrationCheck
if errorlevel 1 goto failed

echo.
echo ==== Music window routing ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out edu.batstateu.javajolt.ui.swing.MusicNavigationCheck
if errorlevel 1 goto failed

echo.
echo ==== Dashboard refinements ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out edu.batstateu.javajolt.ui.swing.DashboardRefinementCheck
if errorlevel 1 goto failed

echo.
echo ==== Countdown sound tuning ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out CountdownSoundCheck
if errorlevel 1 goto failed

echo.
echo ==== Perfect jingle and music ducking ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out edu.batstateu.javajolt.ui.swing.JingleDuckingCheck
if errorlevel 1 goto failed

echo.
echo ==== Adaptive quiz layout and editor usability ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out QuizLayoutCheck
if errorlevel 1 goto failed

echo.
echo ==== Coding layouts through StagePreview ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out QuizStagePreviewCheck
if errorlevel 1 goto failed

echo.
echo ==== Java code editor editing and history ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out JavaCodeEditorCheck
if errorlevel 1 goto failed

echo.
echo ==== Native editor keyboard and clipboard checks ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out JavaCodeEditorGuiCheck
if errorlevel 1 goto failed

echo.
echo ==== Application icons and optional resource loading ====
java -Djava.util.prefs.PreferencesFactory=IsolatedPreferencesFactory -cp out ApplicationIconCheck
if errorlevel 1 goto failed

echo ALL JAVAJOLT TEST SUITES PASSED
pause
exit /b 0

:failed
echo.
echo A test or compilation failed. Please copy the error output.
pause
exit /b 1

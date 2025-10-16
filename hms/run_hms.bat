@echo off
echo Starting Hospital Management System...
echo.
echo Make sure MySQL is running and the database is set up.
echo If not, use the "Initialize DB" button in the login screen.
echo.
echo Compiling latest changes...
javac -cp "libs/mysql-connector-j-9.0.0.jar" -d out src/main/java/com/hms/App.java src/main/java/com/hms/db/Database.java src/main/java/com/hms/ui/*.java src/main/java/com/hms/util/*.java
if %errorlevel% neq 0 (
    echo Compilation failed!
    pause
    exit /b 1
)
echo Compilation successful!
echo.
echo Copying resources...
copy "src\main\resources\application.properties" "out\" >nul
copy "src\main\resources\schema.sql" "out\" >nul
copy "src\main\resources\seed.sql" "out\" >nul
echo.
echo Launching application...
java -cp "out;lib/mysql-connector-j-9.0.0.jar" com.hms.App
pause

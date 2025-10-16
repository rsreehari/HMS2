Hospital Management System (Java Swing + MySQL)

Prerequisites
- Java 11+
- MySQL server
- Maven (optional for build; you can also compile with `javac`)

Setup
1) Create DB and tables:
   - Open MySQL client and run `src/main/resources/schema.sql` then `seed.sql`.

2) Configure DB credentials:
   - Update `src/main/resources/application.properties` (db.user, db.password, db.url if needed).

Build & Run with Maven (recommended)
- Install Maven if not installed.
- From `hms/` run:
  - `mvn -q clean package`
  - `mvn -q exec:java`

Run without Maven (manual)
- Ensure `mysql-connector-j` jar is on classpath.
- Example (PowerShell):
  - `javac -cp lib/mysql-connector-j-9.0.0.jar -d out src/main/java/com/hms/**/*.java`
  - `xcopy src\main\resources out /E /I /Y`
  - `java -cp out;lib/mysql-connector-j-9.0.0.jar com.hms.App`

Default credentials
- username: `admin`
- password: `admin`

Modules
- Login -> Reception Dashboard -> Patients/Rooms/Departments/Employees


# DEIHS MMS — Running the Database from the Terminal (Demo Guide)

Purpose: show exactly how to start MySQL/MariaDB **without opening XAMPP's GUI**, import the
database, connect the DEIHS MMS app, and prove the connection works. Follow the section that
matches the demo PC.

---

## 0. What "running the database" means

The DEIHS MMS app does **not** contain its own database. It connects over TCP to a database
server. Two things must be true before login works:

1. The **database server** (mysqld / mariadbd) is running and listening on `127.0.0.1:3306`.
2. The **database `deihs_mms`** exists inside that server (created once by importing
   `database/deihs_mms.sql`).

If either is missing, login shows:

```
Cannot reach the database at 127.0.0.1:3306. Start MySQL (XAMPP)...
```

The app reads `src/main/resources/db.properties`:

```
db.host=127.0.0.1
db.port=3306
db.name=deihs_mms
db.user=root
db.password=
```

So the default demo setup is: **MySQL on port 3306, user `root`, empty password** (the XAMPP
default).

---

## A. Windows + XAMPP (most common demo setup)

### A1. Open a terminal

Press `Win + R`, type `cmd`, press Enter. (PowerShell also works.)

### A2. Go to the MySQL binaries

```bat
cd C:\xampp\mysql\bin
```

If XAMPP is installed elsewhere, adjust the path (e.g. `D:\xampp\mysql\bin`).

### A3. Start the database server

```bat
mysqld.exe --console
```

- Keep this window **open** — closing it stops the database.
- `--console` shows the server log in the window (useful during the demo).
- Alternative one-liner that starts it in the background:

```bat
start "" mysqld.exe
```

### A4. Verify it is running (second terminal window)

Open a **new** Command Prompt and run:

```bat
cd C:\xampp\mysql\bin
mysql.exe -u root -e "SELECT VERSION();"
```

Expected: a version line such as `10.4.32-MariaDB` or `8.0.x`. If you get
"Can't connect", the server is not up yet — wait a few seconds and retry.

### A5. Import the database (first time only)

```bat
mysql.exe -u root < C:\path\to\deihs-mms\database\deihs_mms.sql
```

Replace `C:\path\to\deihs-mms` with the real project folder. This command drops and recreates
the `deihs_mms` database, so **only run it when you want a fresh demo data set** (it erases
previous demo records).

### A6. Confirm the database exists

```bat
mysql.exe -u root -e "SHOW DATABASES LIKE 'deihs_mms'; SHOW TABLES FROM deihs_mms;"
```

You should see `deihs_mms` and tables such as `users`, `requests`, `equipment`, `facilities`.

### A7. Start the DEIHS MMS app (third terminal window)

```bat
cd C:\path\to\deihs-mms
run.bat
```

or, if the JAR is already built:

```bat
java -jar target\deihs-mms-1.0.0.jar
```

### A8. Stop everything after the demo

- Close the app window.
- In the MySQL window press `Ctrl + C`, or in another terminal:

```bat
mysqladmin.exe -u root shutdown
```

---

## B. Linux + XAMPP

```bash
# Start Apache + MySQL
sudo /opt/lampp/lampp start

# Or start only the database
sudo /opt/lampp/lampp startmysql
```

Verify and import:

```bash
/opt/lampp/bin/mysql -u root -e "SELECT VERSION();"
/opt/lampp/bin/mysql -u root < database/deihs_mms.sql
/opt/lampp/bin/mysql -u root -e "SHOW DATABASES LIKE 'deihs_mms';"
```

Run the app:

```bash
cd ~/deihs-mms
./run.sh
```

Stop the database:

```bash
sudo /opt/lampp/lampp stopmysql
```

---

## C. Linux with a system MariaDB/MySQL service (no XAMPP)

```bash
# Start now and on every boot
sudo systemctl start mariadb
sudo systemctl enable mariadb

# Verify the port is listening
ss -ltnp | grep 3306
mysqladmin ping
```

### C1. Create a dedicated app user (recommended)

On Debian/Ubuntu the `root` account often uses `unix_socket` authentication, which means the
app's TCP login as `root` with an empty password is rejected. Create an app user instead:

```bash
sudo mariadb
```

```sql
CREATE DATABASE IF NOT EXISTS deihs_mms
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'deihs'@'127.0.0.1' IDENTIFIED BY 'deihs123';
GRANT ALL PRIVILEGES ON deihs_mms.* TO 'deihs'@'127.0.0.1';
FLUSH PRIVILEGES;
EXIT;
```

Import the schema as that user:

```bash
mariadb -h 127.0.0.1 -u deihs -pdeihs123 < database/deihs_mms.sql
```

### C2. Point the app at that user

Create `db.local.properties` in the project folder (it is git-ignored):

```properties
db.host=127.0.0.1
db.port=3306
db.name=deihs_mms
db.user=deihs
db.password=deihs123
```

Then run:

```bash
./run.sh
```

Or without a file:

```bash
JAVA_OPTS="-Ddb.user=deihs -Ddb.password=deihs123" ./run.sh
```

---

## D. Connecting to a database on another PC (LAN demo)

Start MySQL on the "server" PC and allow remote connections, then point every client PC at it:

```bash
JAVA_OPTS="-Ddb.host=192.168.1.10 -Ddb.port=3306" ./run.sh
```

Checklist for the server PC:

- MySQL `bind-address` allows the LAN interface (XAMPP usually does).
- The app user is allowed from the client host, e.g. `'deihs'@'192.168.1.%'`.
- Firewall allows TCP 3306 from the LAN.
- All PCs are on the same network.

---

## E. Troubleshooting table

| Symptom | Meaning | Fix |
|---|---|---|
| `Cannot reach the database at 127.0.0.1:3306` | Nothing is listening on that port | Start mysqld/mariadbd; check the port in `db.properties` |
| `Access denied for user 'root'@'localhost'` | Server is up, credentials/auth method wrong | Use the app user from section C1, or set a root password and put it in `db.local.properties` |
| `Unknown database 'deihs_mms'` | Server is up but schema not imported | Run the import command (A5 / B / C1) |
| Login works but tables are empty | Wrong/old database imported | Re-import `database/deihs_mms.sql` |
| `Address already in use` | Another MySQL is already running on 3306 | Use the running one, or change `db.port` and restart |
| App connects on one PC but not another | DB is local-only | Use section D (LAN host/port) |

Useful checks:

```bash
# Linux: is the port open?
ss -ltnp | grep 3306

# Windows: is the port open?
netstat -ano | findstr :3306

# Can the credentials log in at all?
mysql -h 127.0.0.1 -P 3306 -u root -e "SELECT 1;"
```

---

## F. Demo-day checklist (say this to the panel)

1. "First, I start the database server from the terminal with `mysqld.exe --console`."
2. "Second, I verify the connection with `mysql -u root -e "SELECT VERSION();"`."
3. "Third, I confirm the `deihs_mms` database and tables exist."
4. "Fourth, I launch the system with `run.bat` / `./run.sh`."
5. "Fifth, I log in as `admin` / `admin123` to demonstrate the workflow."

Keep the MySQL terminal window visible during the demo — it proves the database is running
locally and is not a mock.

---

## G. Default accounts (from the seed data)

| Username | Password | Role |
|---|---|---|
| `admin` | `admin123` | School Administrator |
| `mhead` | `head123` | Maintenance Head |
| `tech1` | `tech123` | Maintenance Personnel |
| `tech2` | `tech123` | Maintenance Personnel |
| `jcruz` | `staff123` | Teacher / Staff |
| `msantos` | `staff123` | Teacher / Staff |

Change these passwords before any real deployment.

# EduSphere Student Management System

Production-quality **Java 17+ / JavaFX / MongoDB Atlas** desktop Student Management System built with MVC + Repository + Service architecture, BCrypt security, RBAC, Demo Mode safeguards, and PDF/Excel/CSV reporting.

---

## 1. MongoDB Atlas Setup (Free M0 Cluster)

1. **Create a MongoDB Atlas Account & M0 Cluster**
   - Sign in at [cloud.mongodb.com](https://cloud.mongodb.com) and click **Create** (select the **M0 Free** tier, pick your closest cloud region, and name the cluster e.g. `EduSphereCluster`).
2. **Create a Database User**
   - Under **Security → Database Access**, click **Add New Database User**.
   - Choose **Password** authentication, enter a username and strong password (avoid special URL characters or URL-encode them), and grant **Read and write to any database** (or scoped to `student_management`).
3. **Allow Your IP Under Network Access**
   - Under **Security → Network Access**, click **Add IP Address**.
   - Click **Add Current IP Address** (or `0.0.0.0/0` temporarily for testing from dynamic IPs) and confirm.
4. **Copy the Connection String**
   - Go to **Deployment → Database → Connect → Drivers** (Java 4.3 or later).
   - Copy the `mongodb+srv://...` connection string.
5. **Configure `config.properties`**
   - Copy `config.properties.example` to `config.properties` in the project root:
     ```properties
     mongodb.uri=mongodb+srv://<username>:<password>@<cluster-url>/?retryWrites=true&w=majority&appName=EduSphereSMS
     mongodb.database=student_management
     demo.enabled=true
     demo.session.ttl.minutes=30
     ```
   - Alternatively, export `MONGO_URI` as an environment variable (takes precedence over `config.properties`).

---

## 2. Build & Run Instructions

### Prerequisites
- **JDK 17+** (tested with Temurin JDK)
- **Apache Maven 3.9+**

### Run in Development Mode
```bash
mvn clean javafx:run
```

### Run JUnit 5 Tests
```bash
mvn test
```

### Build & Run Packaged Uber-JAR
```bash
mvn clean package
java -jar target/student-management-system-1.0.0-shaded.jar
```

---

## 3. Seeded Accounts

| Role | Username | Password | Notes |
|---|---|---|---|
| Production Admin | `admin` | `Admin@1234` | Real admin; can reset demo data |
| Demo Admin | `demo.admin` | `Admin@123` | One-click Try Demo |
| Demo Teacher | `demo.teacher` | `Teacher@123` | Assigned to 2 classes (`CS-3A`, `CS-3B`) & 16 students |
| Demo Student | `demo.student` | `Student@123` | Alex Rivera (`CS2026-001`) with attendance, marks, timetable, fees |

Set `demo.enabled=false` in `config.properties` to disable the Try Demo panel for production deployments.

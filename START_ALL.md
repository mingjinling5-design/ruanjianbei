# One-click full startup

Use this on Windows to start the whole project:

```powershell
.\start-all.bat
```

Or run the PowerShell script directly:

```powershell
.\start-all.ps1
```

The script starts Docker Desktop when possible, packages the Spring Boot backend, and starts these Docker Compose services:

- MySQL
- Redis
- backend
- frontend

After startup, open:

- Frontend: http://localhost:5173
- User login: http://localhost:5173/user/login
- Admin login: http://localhost:5173/admin/login
- Admin page: http://localhost:5173/admin/overview
- Backend health: http://localhost:8080/api/health
- Knife4j docs: http://localhost:8080/doc.html

Useful options:

```powershell
.\start-all.ps1 -SkipPackage
.\start-all.ps1 -NoDockerAutoStart
.\start-all.ps1 -DockerTimeoutSeconds 300 -ServiceTimeoutSeconds 300
```

Stop services with:

```powershell
.\stop.ps1
```

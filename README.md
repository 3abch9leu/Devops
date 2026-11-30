# DevOps project: App Gestion des Projets

This repository contains the Spring Boot API and Angular application from the course sample. The files added for this work prepare it for Maven/npm checks, Jenkins, Docker Compose, SonarQube, and Grafana.

## What is in place

- Jenkins runs in the Vagrant Ubuntu VM at `http://192.168.33.10:8080`.
- Docker Engine and Docker Compose are installed in that VM. Jenkins is in the `docker` group so a pipeline can build and start containers.
- Jenkins runs the `AppGestionDesProjets-CI-CD` pipeline from the `Jenkinsfile`. It checks backend/frontend code, runs SonarQube, builds the images, skips external image publishing by default, and deploys the local stack.
- Jenkins stores the local SonarQube token as secret-text credential `sonarqube-ci-token`. The token is not in this repository.
- The backend test and frontend build/test have passed locally.
- `backend/Dockerfile` and `frontend/Dockerfile` build the API and Angular UI.
- `compose.yaml` defines MySQL, the API, the UI, Prometheus, Grafana, and optional SonarQube on a dedicated network. MySQL data is stored in the `mysql-data` volume.
- Spring Boot exposes health and Prometheus metrics at `/actuator/health` and `/actuator/prometheus`.
- Prometheus is configured to collect backend metrics. Grafana is preconfigured with Prometheus and an application overview dashboard.
- The Angular tests now provide a router and check the current navigation instead of the removed starter-page heading.

The Jenkins `MonPremierJob` shown in the screenshots was a successful Freestyle practice job. It is separate from this application pipeline.

## Run the application locally in the VM

Open PowerShell in `C:\Users\GIGABYTE\Documents\Vagrant\ubunto`, then:

```powershell
vagrant up
vagrant ssh
```

Inside the VM:

```bash
cd /vagrant/app
cp .env.example .env
docker compose up -d --build
docker compose ps
```

`.env` contains classroom-only demo values and is ignored by Git. Change the passwords there before exposing the VM beyond your own computer.

Open these pages on Windows:

| Service | Address | Local demo sign-in |
|---|---|---|
| Angular application | http://192.168.33.10:4200 | — |
| Spring Boot API health | http://192.168.33.10:8081/actuator/health | — |
| Prometheus | http://192.168.33.10:9090 | — |
| Grafana | http://192.168.33.10:3000 | `admin` / `admin` |

Grafana opens with the provisioned **App Gestion des Projets** dashboard. These are local classroom defaults; change demo passwords before exposing the VM to other networks.

To stop containers while preserving the database and monitoring data:

```bash
docker compose down
```

The named volumes remain. `docker compose down -v` deletes them and their stored data.

## Build and test

The backend's Spring context test needs a reachable MySQL instance. Start the database first:

```bash
cd /vagrant/app
docker compose up -d mysql
cd backend
SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:3306/test_db?createDatabaseIfNotExist=true' \
SPRING_DATASOURCE_USERNAME=devops \
SPRING_DATASOURCE_PASSWORD=devops123 \
./mvnw -B -ntp clean verify
```

For the frontend on Windows (Node.js 22 or newer):

```powershell
cd C:\Users\GIGABYTE\Documents\Vagrant\ubunto\app\frontend
npm ci
npm test -- --watch=false
npm run build
```

## Run the Jenkins pipeline

The intended Jenkins job is **AppGestionDesProjets-CI-CD**, using **Pipeline script from SCM**:

- Repository URL: `file:///vagrant/app`
- Branch: `*/main`
- Script path: `Jenkinsfile`

The source is currently a local clone of the course repository. A read-only Git service exposes the VM's local `main` branch to Jenkins at `git://127.0.0.1:9418/app.git`. It listens only on the VM's loopback address and avoids weakening the Git plugin's local-file checkout protection. This lets the pipeline use your unpushed local commits.

The pipeline uses this SonarQube credential in Jenkins:

| Credential ID | Type | Purpose |
|---|---|---|
| `sonarqube-ci-token` | Secret text | Submit scans to the local SonarQube service |

Open Jenkins at http://192.168.33.10:8080 and select **AppGestionDesProjets-CI-CD** to see builds. The pipeline's Docker Hub publishing parameter is off by default.

The `PUSH_IMAGE` parameter is off by default. Turn it on only after the Docker Hub credential has been added. Set the `DOCKER_IMAGE` build parameter to the image name required by the assignment, including your Docker Hub account namespace, for example `dockerhub_username/nomprenom_classe_nomprojet` (lowercase for Docker Hub).

The student name, class, GitHub account/repository, and Docker Hub account are intentionally placeholders until you provide the values. The current checkout's `origin` is the course sample; it has not been changed to your personal repository and nothing has been pushed.

## SonarQube and monitoring

The pipeline starts SonarQube for its analysis stage and stops it afterward to limit memory use in the 4 GB VM. To inspect it manually:

```bash
cd /vagrant/app
docker compose --profile analysis up -d sonarqube
```

Open http://192.168.33.10:9000 to view the local SonarQube analysis. The VM is configured to keep the required `vm.max_map_count` value after reboot.

Prometheus scrapes Spring Boot every 15 seconds. Grafana's dashboard shows backend availability, HTTP request rate, and JVM heap usage. Generate traffic by opening the Angular app or calling an API endpoint, then allow a minute for metrics to appear.

## Still needed for a fully submitted project

1. Replace `etudiant`/`classe`/`nomprojet` placeholders with your required student and class values.
2. Create or choose your personal GitHub repository using the course naming format, then push this prepared branch there.
3. Add a Docker Hub username/token in Jenkins as username/password credential ID `dockerhub-credentials`, set the `DOCKER_IMAGE` parameter to your account and required image name, then enable `PUSH_IMAGE`. Docker Hub publishing cannot run without your account/token.
4. Save evidence of the successful Jenkins build, SonarQube result, Docker containers, and Grafana dashboard for your course demonstration.

The Docker build context excludes local `node_modules` and build caches. External publication and account credentials are not included in this checkout. The first Jenkins run is being completed locally; update this section with its final result after the run finishes.

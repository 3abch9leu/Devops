# DevOps project: App Gestion des Projets

This repository contains the Spring Boot API and Angular application from the course sample. The files added for this work prepare it for Maven/npm checks, Jenkins, Docker Compose, SonarQube, and Grafana.

## What is in place

- Jenkins runs in the Vagrant Ubuntu VM at `http://192.168.33.10:8080`.
- Docker Engine and Docker Compose are installed in that VM. Jenkins is in the `docker` group so a pipeline can build and start containers.
- `Jenkinsfile` defines checkout, backend verification, frontend tests/build, SonarQube analysis, image build, optional Docker Hub push, and deployment.
- `backend/Dockerfile` and `frontend/Dockerfile` build the API and Angular UI.
- `compose.yaml` starts MySQL, the API, the UI, Prometheus, and Grafana on a dedicated network. MySQL data is stored in the `mysql-data` volume.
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
docker compose up -d --build
docker compose ps
```

Open these pages on Windows:

| Service | Address | Local demo sign-in |
|---|---|---|
| Angular application | http://192.168.33.10:4200 | — |
| Spring Boot API health | http://192.168.33.10:8080/actuator/health | — |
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

## Set up the Jenkins pipeline

In Jenkins, create a **Pipeline** job (for example, `AppGestionDesProjets-CI-CD`). Set **Pipeline script from SCM** and select Git:

- Repository URL: `file:///vagrant/app`
- Branch: `*/main`
- Script path: `Jenkinsfile`

The source is currently a local clone of the course repository. Jenkins checks it from the VM's shared `/vagrant` folder, so this job works before publishing to a personal GitHub repository.

The pipeline uses these Jenkins credential IDs:

| Credential ID | Type | Purpose |
|---|---|---|
| `sonarqube-token` | Secret text | Submit scans to the local SonarQube service |
| `dockerhub-credentials` | Username and password/token | Push the API and frontend images |

The `PUSH_IMAGE` parameter is off by default. Turn it on only after the Docker Hub credential has been added. Set the `DOCKER_IMAGE` build parameter to the image name required by the assignment, including your Docker Hub account namespace, for example `dockerhub_username/nomprenom_classe_nomprojet` (lowercase for Docker Hub).

The student name, class, GitHub account/repository, and Docker Hub account are intentionally placeholders until you provide the values. The current checkout's `origin` is the course sample; it has not been changed to your personal repository and nothing has been pushed.

## SonarQube and monitoring

SonarQube runs only when needed, to limit memory use in the 4 GB VM:

```bash
cd /vagrant/app
docker compose --profile analysis up -d sonarqube
```

Wait for http://192.168.33.10:9000 to become ready, set up a SonarQube analysis token, and save it in Jenkins Credentials as secret text with ID `sonarqube-token`. The Jenkins pipeline stops SonarQube after the scan. The VM's `vm.max_map_count` was set for the current session; after a VM restart, run `sudo sysctl -w vm.max_map_count=262144` before starting SonarQube if it does not start.

Prometheus scrapes Spring Boot every 15 seconds. Grafana's dashboard shows backend availability, HTTP request rate, and JVM heap usage. Generate traffic by opening the Angular app or calling an API endpoint, then allow a minute for metrics to appear.

## Still needed for a fully submitted project

1. Replace `etudiant`/`classe`/`nomprojet` placeholders with your required student and class values.
2. Create or choose your personal GitHub repository using the course naming format, then push this prepared branch there.
3. Add the SonarQube and Docker Hub credentials in Jenkins. Docker Hub push cannot run without your account/token.
4. Run the Jenkins pipeline and save evidence of its successful build, SonarQube result, Docker containers, and Grafana dashboard for your course demonstration.

The repository is prepared locally, but external publication and account credentials are not included in this checkout.

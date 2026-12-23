# DevOps project: App Gestion des Projets

This repository contains the Spring Boot API and Angular application from the course sample. The files added for this work prepare it for Maven/npm checks, Jenkins, Docker Compose, SonarQube, and Grafana.

## Status on 23 December 2026 (read this first)

Where this section and the older notes below disagree, this section is correct.

### Verified: Jenkins build #16 passed (commit a49f6cc)
- Checkout, Build, backend tests (7 of 7), frontend tests (2 of 2), package, Docker image build.
- Docker Hub push, tag `16`: `aziznasri/nasrimohamedaziz_4ssa4_gestionprojets` and `aziznasri/nasrimohamedaziz_4ssa4_gestionprojets-frontend`.
- Deploy and monitor, SonarQube analysis, Quality Gate **OK**.
- Grafana crashed after that deployment (damaged image); downloading the image again fixed it. Grafana health is OK and Prometheus reaches the backend.
- Source code: https://github.com/3abch9leu/Devops.git

### Builds after #16 (not a full pass)
Code newer than a49f6cc (security fixes, Angular 22.3.4, download cache, retries) has not passed a full pipeline yet.
Builds #17 to #20 stopped on the VM or network: library download, Docker cache error, Docker Hub upload.
Build #17 passed the tests with the security fixes (7 backend, 2 frontend), and the images built in #20. Docker Hub tag `16` is the code from build #16.

### Pipeline order
Checkout, Build, Backend tests, Frontend tests and build, Package, Build images, Push images, Deploy and monitor, SonarQube analysis, Quality Gate.
SonarQube is last because it is very slow on a 4 GB VM and blocked the required stages. A failed gate marks the build as failed but does not undo the push.

### Show it to your teacher
1. In `C:\Users\GIGABYTE\Documents\Vagrant\ubunto` run `vagrant up`, then `vagrant ssh`, then `cd /vagrant/app && docker compose up -d mysql backend frontend prometheus grafana`.
2. Application: http://192.168.33.10:4200/entreprises
3. Jenkins: http://192.168.33.10:8080, job **AppGestionDesProjets-CI-CD**, build #16 (stages and console).
4. Docker Hub: https://hub.docker.com/u/aziznasri
5. Grafana: http://192.168.33.10:3000, Prometheus: http://192.168.33.10:9090
6. SonarQube is stopped to save memory: `docker compose --profile analysis up -d sonarqube`, wait several minutes, open http://192.168.33.10:9000

### Explain it in one sentence
I push code with Git, and Jenkins builds it, tests it, makes Docker images, publishes them, deploys them and checks code quality.

### Limits to know
- Do not start a new build just before the demo: a build takes over an hour here and pauses the app during SonarQube.
- The GitHub webhook is optional and not configured. Jenkins reads a local copy of the repository inside the VM.
- The API has no login, and MySQL, Grafana and SonarQube use classroom passwords. Do not expose the VM outside your computer.
- `backend/backend/` is an old duplicate that the pipeline does not use.

## Short pipeline for the mi-validation

Jenkins job `devops-pipeline-short` uses `Jenkinsfile.short` and has only the required stages: Checkout, Build, Tests (backend), Docker Build, Docker Push (backend image).

Verified on 23 December 2026: build #1 passed every stage in about 7 minutes (commit `99f6087`, 7 of 7 tests), and pushed `aziznasri/nasrimohamedaziz_4ssa4_gestionprojets:short-1`.

Build #2 also passed every stage with Checkout taken directly from <https://github.com/3abch9leu/Devops.git> (commit `47655e6`, image tag `short-2`). This job no longer uses the local copy in the VM; the full pipeline job still does.

Automatic start: the job checks GitHub every 2 minutes (**Poll SCM**, `H/2 * * * *`) and builds after a new push. This is not a webhook: GitHub cannot reach the VM's private address.

To show it: open <http://192.168.33.10:8080/job/devops-pipeline-short/>, then build #1, then **Pipeline Overview**.

## Kubernetes with Minikube

- **Kubernetes** runs containers for you: it starts them, restarts them if they crash, and connects them.
- **Minikube** is a small Kubernetes that runs on one machine, here inside the Vagrant VM.
- A **pod** is one running copy of a container. A **service** gives pods a fixed name and port.

`k8s/app.yaml` defines three pods: MySQL, Spring Boot (`backend`) and Angular (`frontend`). The site is at <http://192.168.33.10:30080>. Monitoring (Prometheus, Grafana) and SonarQube still run with Docker Compose, not in Kubernetes.

The `Deploy to Kubernetes` stage of `Jenkinsfile.short` loads the new backend image into Minikube and applies the file. The frontend pod uses the image from build #20.

After restarting the VM, start Minikube again:

```bash
sudo -u jenkins -H minikube start
sudo -u jenkins -H kubectl get pods
```

## Detailed implementation record

This section records the local work completed on 8 December 2026. The code changes are committed locally as `1e5dbc9` (tests and coverage) and `2cb49d8` (pass the saved Sonar token to the scanner). They are available in the VM's Jenkins mirror, but have not been pushed to GitHub.

### Files changed

| File | What changed and why |
|---|---|
| `Jenkinsfile` | Uses Jenkins's SonarQube plugin environment to run the Maven scan, waits for the SonarQube Compute Engine task, checks its Quality Gate result, and only then packages and archives the JAR and builds images. A non-`OK` gate stops later stages. |
| `backend/pom.xml` | Adds Sonar project key/name/URL, imports the JaCoCo XML report path, adds Mockito's JUnit 5 integration for unit tests, and configures JaCoCo to collect test coverage and write `backend/target/site/jacoco/jacoco.xml` during `verify`. |
| `backend/src/test/java/tn/esprit/backend/service/impl/EntrepriseServiceImplTest.java` | Adds six isolated unit tests for adding, updating, deleting, looking up, and listing enterprises. The repository is mocked so these tests do not need a database. |

The existing `BackendApplicationTests.contextLoads` test is still present. It starts the Spring application context and needs MySQL. The six new service tests are unit tests; they verify repository calls and results without starting Spring.

### Jenkins and SonarQube setup

- Jenkins is at http://192.168.33.10:8080; the job is **AppGestionDesProjets-CI-CD**.
- The SonarQube Jenkins plugin `sonar` version `2.19.1` is installed and loaded. The initially extracted plugin directory was incomplete, so it was preserved as `sonar.incomplete-20261208` and Jenkins re-extracted the verified plugin archive.
- Jenkins global configuration now contains an installation named **Local SonarQube**, pointing to `http://localhost:9000` from inside the VM. The saved secret-text credential ID is `sonarqube-ci-token`; its value is not stored in this repository or printed here.
- SonarQube is at http://192.168.33.10:9000. The project key in `backend/pom.xml` is `app-gestion-projets`.
- The Quality Gate stage currently polls SonarQube's Compute Engine task and project status APIs using the Jenkins credential. I attempted to create the webhook with that credential, but SonarQube returned HTTP 403 because it lacks permission to manage webhooks. This polling design avoids needing that optional webhook; the credential's scan and gate permissions still need a successful Jenkins verification.
- If the course evaluator specifically requires a webhook, a SonarQube project administrator must add one for this project pointing to `http://172.18.0.1:8080/sonarqube-webhook/`. The existing scanner token cannot create it.

### Current pipeline order

1. **Checkout** gets the configured SCM revision.
2. **Backend tests** starts MySQL and runs `clean verify`; JUnit reports are published.
3. **Frontend tests and build** runs `npm ci`, the Angular tests, and the production build in Node 22.
4. **SonarQube analysis** starts SonarQube if needed, waits until it is ready, then scans with `withSonarQubeEnv('Local SonarQube')`.
5. **Quality Gate** reads the scanner's `report-task.txt`, waits for the Compute Engine task to finish, then checks the gate. Anything other than `OK` fails the pipeline.
6. **Package** packages the backend after the gate passes and archives the JAR.
7. **Build container images** builds backend and frontend images.
8. **Push images** runs only when `PUSH_IMAGE` is enabled and the Docker Hub credential exists.
9. **Deploy and monitor** starts the app plus Prometheus and Grafana.

The pipeline's `post` action stops SonarQube after the run to reduce memory pressure in the 4 GB VM. The existing VM was resumed without deleting its Vagrant disk or snapshots.

### Test evidence recorded locally

I ran the backend verification in the Vagrant VM against its MySQL service:

```bash
cd /vagrant/app
SPRING_DATASOURCE_URL='jdbc:mysql://localhost:3306/test_db?createDatabaseIfNotExist=true' \
SPRING_DATASOURCE_USERNAME=devops \
SPRING_DATASOURCE_PASSWORD=devops123 \
bash backend/mvnw -f backend/pom.xml -B -ntp clean verify
```

Result: **BUILD SUCCESS**; seven tests ran with zero failures or errors (one Spring context test and six service unit tests). JaCoCo analyzed nine backend classes and generated the XML report at `backend/target/site/jacoco/jacoco.xml`. This local run took about 7 minutes 28 seconds in the VM. The wrapper was invoked with `bash` because the Windows-shared folder does not honor its executable bit; Jenkins runs from its Linux workspace and the pipeline applies `chmod +x` there.

### Still to verify or provide

- Jenkins build #9 ran the updated backend tests (7 passed) and frontend tests/build (2 tests passed), but Sonar analysis failed with HTTP 401 because the scanner did not receive the token.
- I fixed the scanner credential binding and committed it as `2cb49d8`. Jenkins build #10 repeated the backend tests (7 passed) and frontend tests/build (2 passed). At the last confirmed check, SonarQube was still `STARTING` after the pipeline restarted it, and Jenkins was waiting for it to become ready. The final scan and gate result for build #10 have not been confirmed.
- The pipeline stages after SonarQube (Quality Gate, package, image build, deploy/monitor) still need a successful Jenkins run.
- Prometheus/Grafana deployment previously failed during an image download; retry after the CI build.
- The teacher's Docker Hub push needs the student's final image name and a `dockerhub-credentials` Jenkins credential. `PUSH_IMAGE` remains off by default.
- The repository's `origin` points to `https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets.git`, but these latest changes have not been pushed there. Docker Hub publication and GitHub webhook setup are also not complete.
- Student name/class and Docker Hub namespace remain placeholders, as requested.

## What is in place

- Jenkins runs in the Vagrant Ubuntu VM at `http://192.168.33.10:8080`.
- Docker Engine and Docker Compose are installed in that VM. Jenkins is in the `docker` group so a pipeline can build and start containers.
- Jenkins runs the `AppGestionDesProjets-CI-CD` pipeline from the `Jenkinsfile`.
- Jenkins stores the local SonarQube token as secret-text credential `sonarqube-ci-token`. The token is not in this repository.
- Jenkins build #8 passed the then-current backend tests, frontend tests/build, SonarQube analysis, and backend/frontend image builds. Deployment stopped while Docker was downloading a monitoring image layer and the registry connection reset. Docker Hub push was skipped because account credentials were not set.
- Build #10 passed the new backend and frontend test/build stages. Its SonarQube scan and all later stages remain unverified because SonarQube was still starting during the last check. Jenkins and the Vagrant VM were reachable before that check; the VM became slow to respond while SonarQube restarted.
- Prometheus and Grafana still need a deployment retry and verification.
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

The Jenkins job is **AppGestionDesProjets-CI-CD**, using **Pipeline script from SCM**:

- Repository URL: `git://127.0.0.1:9418/app.git`
- Branch: `*/main`
- Script path: `Jenkinsfile`

The source is currently a local clone of the course repository. A read-only Git service exposes the VM's local `main` branch to Jenkins at `git://127.0.0.1:9418/app.git`. It listens only on the VM's loopback address and avoids weakening the Git plugin's local-file checkout protection. This lets the pipeline use your unpushed local commits.

The pipeline uses this SonarQube credential in Jenkins:

| Credential ID | Type | Purpose |
|---|---|---|
| `sonarqube-ci-token` | Secret text | Submit scans to the local SonarQube service |

Open Jenkins at http://192.168.33.10:8080 and select **AppGestionDesProjets-CI-CD** to see builds. Build #10 is the latest verification run: its seven backend tests and two frontend tests passed, as did the Angular production build. Build #9's Sonar scan returned HTTP 401; the token binding was fixed in commit `2cb49d8`, but build #10's Sonar scan and Quality Gate result have not been confirmed yet.

The `PUSH_IMAGE` parameter is off by default. Turn it on only after the Docker Hub credential has been added. Set the `DOCKER_IMAGE` build parameter to the image name required by the assignment, including your Docker Hub account namespace, for example `dockerhub_username/nomprenom_classe_nomprojet` (lowercase for Docker Hub).

Student name, class, and Docker Hub namespace are intentionally placeholders until you provide the values. The local Git `origin` is the personal GitHub repository URL supplied for this project; the latest local changes have not been pushed there. Jenkins still checks out the local read-only mirror described above.

## SonarQube and monitoring

The pipeline starts SonarQube for analysis if it is stopped and stops it afterward to limit memory use in the 4 GB VM. To inspect it manually:

```bash
cd /vagrant/app
docker compose --profile analysis up -d sonarqube
```

Open http://192.168.33.10:9000 to view the local SonarQube analysis. The VM is configured to keep the required `vm.max_map_count` value after reboot.

Prometheus scrapes Spring Boot every 15 seconds. Grafana's dashboard shows backend availability, HTTP request rate, and JVM heap usage. Generate traffic by opening the Angular app or calling an API endpoint, then allow a minute for metrics to appear.

## Still needed for a fully submitted project

1. Replace the `nomprenom_classe_nomprojet` and `dockerhub_username` placeholders with the required naming values.
2. Create or choose your personal Git repository using the course naming format and push this prepared branch. The current Jenkins source is a local mirror, not that personal repository.
3. Retry **Deploy and monitor** after the VM can download the Prometheus and Grafana images reliably. The Spring app containers are currently up; monitoring containers are not.
4. Add your Docker Hub username and access token to Jenkins as username/password credential ID `dockerhub-credentials`. Set `DOCKER_IMAGE` to the required lowercase account/image name and enable `PUSH_IMAGE`; publishing was skipped because no personal Docker Hub credential or image name was supplied.
5. After image build and push pass, verify the local stack and save evidence of the Jenkins run, SonarQube result, containers, and Grafana dashboard.
6. A GitHub webhook is optional in the teacher's email. Set it up after Jenkins is pointed at your personal repository if you want pushes to trigger builds automatically.

The Docker build context excludes local `node_modules` and build caches. External publication and account credentials are not included in this checkout. The local SonarQube token stays in Jenkins credentials and is not stored in Git.

## Teacher's mi-validation checklist

The teacher's email requires a personal Git repository, a Jenkins Pipeline with a `Jenkinsfile`, source checkout, Spring Boot build, tests if present, Docker image build, and Docker Hub push. A webhook is optional.

| Email requirement | Current state |
|---|---|
| Personal Git repository | Prepared code exists locally; personal repository/name still needs your account and naming values. |
| Jenkins Pipeline and Jenkinsfile | Pipeline job exists and its Jenkinsfile is configured. |
| Checkout | Works from the VM's local read-only mirror. It must be switched to your personal repository before submission. |
| Spring Boot build and tests | Seven backend tests passed in Jenkins build #10. |
| Tests if they exist | Backend tests passed; two frontend tests and Angular production build passed in Jenkins build #10. JaCoCo generated the backend report. |
| SonarQube and Quality Gate | Build #9 failed scanner authentication (401). Build #10 restarted SonarQube but scan/gate is not confirmed; its credential binding fix is committed in `2cb49d8`. |
| Docker image build | Backend and frontend image builds passed in Jenkins build #8; build #10 has not reached this stage in the verified logs. |
| Local deployment | Existing MySQL, API, and frontend containers were up before the last slow VM check. Pipeline deployment of monitoring services still needs verification. |
| Docker Hub push | Pipeline stage is configured, but it is conditional and was not run because your Docker Hub credential and final image name are not set. |
| Webhook | Optional; not configured. |

SonarQube and Grafana go beyond the requirements listed in the teacher's email. The separate project brief also asks for SonarQube analysis and monitoring, so their setup supports the broader assignment. SonarQube analysis completed successfully in build #8; analysis and Quality Gate for the latest code still need verification.

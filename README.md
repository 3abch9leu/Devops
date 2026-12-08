# DevOps project: App Gestion des Projets

This repository contains the Spring Boot API and Angular application from the course sample. The files added for this work prepare it for Maven/npm checks, Jenkins, Docker Compose, SonarQube, and Grafana.

## Detailed implementation record

This section records the local work completed on 8 December 2026. The latest code changes are in the Windows working tree; they have not yet been committed, copied to Jenkins's Git mirror, or published to GitHub.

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
- The Quality Gate stage currently polls SonarQube's Compute Engine task and project status APIs using the Jenkins credential. I attempted to create the webhook with that credential, but SonarQube returned HTTP 403 because it lacks permission to manage webhooks. This polling design avoids needing that webhook; it still needs confirmation in a Jenkins run that the credential can read the task and gate status.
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

- The updated Jenkinsfile has not yet been run. Its new Sonar plugin binding, Compute Engine polling, and Quality Gate API permissions still need a Jenkins build.
- The updated files need to be committed and copied into the VM's read-only Jenkins Git mirror before that build can use them.
- SonarQube analysis and the gate result from the new tests have not yet been recorded.
- Prometheus/Grafana deployment previously failed during an image download; retry after the CI build.
- The teacher's Docker Hub push needs the student's final image name and a `dockerhub-credentials` Jenkins credential. `PUSH_IMAGE` remains off by default.
- The repository's `origin` points to `https://github.com/Alaa-Rami/DevOps-AppGestionDesProjets.git`, but these latest changes have not been pushed there. Docker Hub publication and GitHub webhook setup are also not complete.
- Student name/class and Docker Hub namespace remain placeholders, as requested.

## What is in place

- Jenkins runs in the Vagrant Ubuntu VM at `http://192.168.33.10:8080`.
- Docker Engine and Docker Compose are installed in that VM. Jenkins is in the `docker` group so a pipeline can build and start containers.
- Jenkins runs the `AppGestionDesProjets-CI-CD` pipeline from the `Jenkinsfile`.
- Jenkins stores the local SonarQube token as secret-text credential `sonarqube-ci-token`. The token is not in this repository.
- In Jenkins build #8, the then-current backend tests, frontend tests/build, SonarQube analysis, and backend/frontend Docker image builds passed. Deployment stopped while Docker was downloading a monitoring image layer and the remote connection reset. The conditional Docker Hub push was skipped because account credentials are not set. The new tests and Quality Gate stage described above have not been run in Jenkins yet.
- The VM's frontend, backend, MySQL, Jenkins, and SonarQube services were running after the latest resume; Prometheus and Grafana still need a deployment retry.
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

Open Jenkins at http://192.168.33.10:8080 and select **AppGestionDesProjets-CI-CD** to see builds. Build #8's tests, SonarQube analysis, and Docker image builds succeeded. Its deployment stage failed while downloading a monitoring image layer because the VM's registry connection reset. The latest local backend verification added six unit tests and JaCoCo coverage, but Jenkins has not yet run those changes.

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
| Spring Boot build and tests | Seven backend tests passed locally on 8 December 2026; the updated Jenkins run is still pending. |
| Tests if they exist | Backend tests and JaCoCo report passed locally; frontend tests and production build passed in Jenkins build #8. |
| Docker image build | Backend and frontend image builds passed in Jenkins build #8; the revised pipeline has not yet rerun them. |
| Local deployment | MySQL, API, and frontend are running from the built images. Jenkins deployment stopped while downloading monitoring image layers. |
| Docker Hub push | Pipeline stage is configured, but it is conditional and was not run because your Docker Hub credential and final image name are not set. |
| Webhook | Optional; not configured. |

SonarQube and Grafana go beyond the requirements listed in the email. The separate project brief also asks for SonarQube analysis and monitoring, so their setup supports the broader assignment. SonarQube analysis was completed successfully in build #8; downloading its image alone would not count as analysis.

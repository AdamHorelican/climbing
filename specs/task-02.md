## Task 2: Production container setup

Goal: Package the app as a Docker image and describe how app + database run
together on the Raspberry Pi (ARM64, 4 GB RAM), so the walking skeleton can
be deployed. The image is built on the Pi from the Git repository.

Scope:
- Dockerfile (multi-stage):
    - build stage: JDK 25 + Maven wrapper, builds the jar with tests skipped
      (tests need Docker and already run on the laptop)
    - runtime stage: JRE 25 only, copies just the jar
    - the app runs as a non-root user inside the container
    - JVM heap must fit inside the container memory limit
- .dockerignore: exclude .env, .git, target/, .idea/
- compose.prod.yaml:
    - db: postgres:17, named volume, NO ports, mem_limit 256m,
      healthcheck with pg_isready
    - app: built from the Dockerfile, ports "127.0.0.1:8080:8080",
      mem_limit 512m, DB_HOST=db, DB_PORT=5432,
      DB_PASSWORD=${DB_PASSWORD:?...} (fail fast)
    - app starts only after db is healthy
    - both: restart: unless-stopped

Out of scope:
- No image registry, no CI/CD, no GitHub Actions.
- No HTTPS or Tailscale config (done by hand).
- No changes to application code or to the dev compose.yaml.

Acceptance criteria (checked by me on the Pi):
- [ ] `sudo docker compose -f compose.prod.yaml up -d --build` succeeds;
  `docker compose ps` shows db as healthy and app as running.
- [ ] `curl http://localhost:8080/api/v1/health` on the Pi returns
  {"status":"UP","database":"UP"}.
- [ ] `sudo ss -tulpn`: 8080 only on 127.0.0.1, port 5432 nowhere.
- [ ] `sudo docker stats --no-stream`: limits 512MiB (app) and 256MiB (db).
- [ ] Without DB_PASSWORD in .env, compose refuses to start with a clear message.
- [ ] No .env file inside the image.
- [ ] After `sudo reboot`, both containers start again by themselves.
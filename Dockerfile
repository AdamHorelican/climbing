# Build stage: compile the jar with the Maven wrapper (tests run on the laptop, they need Docker).
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

# Copy only the build files first, so the dependency layer stays cached when only code changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B -DskipTests package && cp target/*.jar app.jar

# Runtime stage: JRE only, no build tools or sources.
FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /build/app.jar app.jar
USER app
EXPOSE 8080

# 60% of the 512 MiB container limit for the heap leaves ~200 MiB for metaspace, code cache and threads.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/app.jar"]

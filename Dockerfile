# ---- frontend build stage ----
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
# Δεν υπάρχει git μέσα στο image, άρα η έκδοση και το commit δίνονται ως build args.
ARG APP_VERSION=""
ARG COMMIT_HASH=""
ENV APP_VERSION=$APP_VERSION COMMIT_HASH=$COMMIT_HASH
RUN npm run build

# ---- backend build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copy the Maven wrapper, pom and checkstyle config first so dependencies are cached between builds
COPY .mvn/ .mvn/
COPY mvnw pom.xml checkstyle.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
RUN ./mvnw -B -q dependency:go-offline

# Build the application (tests run in CI, they need PostgreSQL)
COPY src/ src/
# Το χτισμένο frontend σερβίρεται από το Spring Boot (classpath:/static/)
COPY --from=frontend /frontend/dist/ src/main/resources/static/
RUN ./mvnw -B -DskipTests package

# ---- runtime stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /app/target/*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
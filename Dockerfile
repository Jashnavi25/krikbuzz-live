FROM node:22-alpine AS frontend
WORKDIR /app
COPY krikbuzz-frontend/package*.json ./
RUN npm install --no-audit --no-fund
COPY krikbuzz-frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY krikbuzz-backend/pom.xml ./
COPY krikbuzz-backend/src ./src
COPY --from=frontend /app/dist ./src/main/resources/static
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /app/target/krikbuzz-backend-1.0.0.jar app.jar
EXPOSE 8080
USER 10001
ENTRYPOINT ["java","-jar","app.jar"]

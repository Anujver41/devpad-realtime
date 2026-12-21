# Stage 1: Build the Frontend [dist folder]
FROM node:20-alpine AS frontend-builder

WORKDIR /app
COPY ./Frontend/package*.json ./
RUN npm install
COPY ./Frontend ./
RUN npm run build 

# Stage 2: Build the Spring Boot Backend with Frontend static assets
FROM maven:3.9-eclipse-temurin-21-alpine AS backend-builder

WORKDIR /app
COPY ./Backend/pom.xml ./
RUN mvn dependency:go-offline -B
COPY ./Backend/src ./src
COPY --from=frontend-builder /app/dist ./src/main/resources/static
RUN mvn package -DskipTests -B

# Stage 3: Runtime image
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
COPY --from=backend-builder /app/target/*.jar /app/app.jar

EXPOSE 3000

CMD ["java", "-jar", "/app/app.jar"]
# This Dockerfile uses multi-stage builds to build the frontend and backend separately, then combine them into a single runtime image.
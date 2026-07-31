FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S ats && adduser -S ats -G ats
COPY --from=build /app/target/*.jar app.jar
RUN mkdir -p /app/data/resumes && chown -R ats:ats /app
USER ats
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

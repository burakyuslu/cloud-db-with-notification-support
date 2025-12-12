FROM eclipse-temurin:17-jdk-jammy
WORKDIR /cloud_dbs
COPY . .
ENTRYPOINT ["java","-jar", "./app.jar"]

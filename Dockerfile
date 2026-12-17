FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY backend/mysql-connector-j-26.7.0.jar /app/lib/mysql-connector.jar
COPY backend/RegistrationSystem.java /app/src/RegistrationSystem.java
COPY frontend/index.html /app/frontend/index.html
RUN mkdir -p /app/out && javac -cp /app/lib/mysql-connector.jar -d /app/out /app/src/RegistrationSystem.java
ENV FRONTEND_PATH=/app/frontend/index.html
EXPOSE 8080
CMD ["sh", "-c", "java -cp /app/out:/app/lib/mysql-connector.jar RegistrationSystem"]

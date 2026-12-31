# 모든 서비스가 이 파일 하나를 쓴다. SERVICE로 어떤 서비스인지 고른다.
FROM eclipse-temurin:21-jre
ARG SERVICE
WORKDIR /app
COPY ${SERVICE}/build/libs/${SERVICE}-0.0.1-SNAPSHOT.jar app.jar
# 컨테이너가 받은 메모리의 70%까지 힙으로 쓴다.
ENV TZ=Asia/Seoul JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
USER 1000
ENTRYPOINT ["java", "-jar", "app.jar"]

# ---------------------------------------------------------------------------
# 后端运行镜像
#
# 采用「先打 jar、再进镜像」：镜像里只有一个已构建好的 jar，启动快、构建可复现。
#
# 构建前置：
#   backend/tools/build-all.sh      # 前端产物已并入 jar 的 static/，产出单 jar
#   docker compose up -d --build    # 由 compose 调用本文件
# ---------------------------------------------------------------------------
FROM eclipse-temurin:17-jre

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms512m -Xmx1024m"

WORKDIR /app

COPY target/jeecg-system-start-3.8.1.jar ./app.jar

EXPOSE 8080

# 不再 sleep 等 MySQL：compose 里用 healthcheck + depends_on: service_healthy 控制顺序，
# 容器崩了能立刻从日志看出来，而不是空等 60 秒
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar --server.port=8080"]

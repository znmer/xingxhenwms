# ---------------------------------------------------------------------------
# MySQL 8.0 初始化镜像
#
# 库结构与演示数据来自 db/xingchenwms-*.sql；脚本按文件名顺序在「数据目录为空」
# 时自动执行一次。因此：
#   * 首次 `docker compose up` 会建库 + 导数据 + 打补丁；
#   * 之后再改 SQL 不会重跑，需要 `docker compose down -v` 清卷后重来。
#
# 注意：dump 里没有 CREATE DATABASE / USE，依赖 compose 传入的 MYSQL_DATABASE，
# 官方 entrypoint 会用 `mysql --database=$MYSQL_DATABASE` 执行这些脚本。
# ---------------------------------------------------------------------------
FROM mysql:8.0

ENV TZ=Asia/Shanghai

COPY xingchenwms-20251114.sql /docker-entrypoint-initdb.d/01-schema-and-data.sql
COPY migration/V20261029__wms_default_values.sql /docker-entrypoint-initdb.d/02-wms-default-values.sql
COPY migration/V20261104__wms_wave_strategy_mixed.sql /docker-entrypoint-initdb.d/03-wms-wave-strategy-mixed.sql

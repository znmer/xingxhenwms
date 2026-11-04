#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# 一键打「单 jar」：前端构建 → 产物落到后端 static/ → mvn package
#
# 用法：
#   tools/build-all.sh                  # 前端 + 后端全量
#   tools/build-all.sh --skip-frontend  # 只重打后端（前端产物已在 static 里或不需要）
#
# 产物：jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.8.1.jar
# 启动：java -jar 该 jar --server.port=8080，浏览器访问 http://localhost:8080/jeecg-boot/
# ---------------------------------------------------------------------------
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ROOT_DIR="$(cd "$BACKEND_DIR/.." && pwd)"
FRONTEND_DIR="$ROOT_DIR/frontend"
STATIC_DIR="$BACKEND_DIR/jeecg-module-system/jeecg-system-start/src/main/resources/static"
START_MODULE="jeecg-module-system/jeecg-system-start"
JAR="$BACKEND_DIR/$START_MODULE/target/jeecg-system-start-3.8.1.jar"

# 后端上下文路径（server.servlet.context-path），前端资源必须挂在同一路径下
CONTEXT_PATH="${CONTEXT_PATH:-/jeecg-boot}"

SKIP_FRONTEND=0
for arg in "$@"; do
  case "$arg" in
    --skip-frontend) SKIP_FRONTEND=1 ;;
    *) echo "未知参数：$arg"; exit 1 ;;
  esac
done

say() { printf '\n\033[1;36m==> %s\033[0m\n' "$1"; }

# ---------- 0. 环境检查 ----------
if [ -z "${JAVA_HOME:-}" ]; then
  echo "未设置 JAVA_HOME。本项目要求 JDK 17（JDK 21/23 编译会因 lombok 报错）。" >&2
  echo "示例：export JAVA_HOME=\"C:/Users/<you>/.jdks/ms-17.0.20.1\"" >&2
  exit 1
fi
JAVA_VER="$("$JAVA_HOME/bin/java" -version 2>&1 | head -1 | sed -E 's/.*"([0-9]+).*/\1/')"
if [ "$JAVA_VER" != "17" ]; then
  echo "当前 JAVA_HOME 是 JDK $JAVA_VER，本项目需要 17。" >&2
  exit 1
fi

# ---------- 1. 前端构建 ----------
if [ "$SKIP_FRONTEND" -eq 0 ]; then
  say "构建前端"
  command -v pnpm >/dev/null 2>&1 || { echo "未安装 pnpm，执行 npm i -g pnpm" >&2; exit 1; }
  cd "$FRONTEND_DIR"
  # node_modules 存在不代表可用：目录被移动/重命名后 pnpm 的软链会指向旧绝对路径，
  # 表现为 "Cannot find module .../cross-env/src/bin/cross-env.js"，所以校验关键包
  if [ ! -d node_modules/cross-env ] || [ ! -d node_modules/vite ]; then
    echo "  依赖缺失或已失效，执行 pnpm install"
    pnpm install
  fi

  # 关键：默认的 .env.production 里 VITE_GLOB_API_URL=/jeecgboot，
  # 但后端 context-path 是 /jeecg-boot，直接打包会让所有接口 404。
  # 这里用 .local 覆盖（Vite 中 .local 优先级最高），构建完即删除，不污染仓库。
  LOCAL_ENV="$FRONTEND_DIR/.env.production.local"
  cat > "$LOCAL_ENV" <<EOF
VITE_PUBLIC_PATH=$CONTEXT_PATH/
VITE_GLOB_API_URL=$CONTEXT_PATH
VITE_GLOB_DOMAIN_URL=http://localhost:8080$CONTEXT_PATH
EOF
  trap 'rm -f "$LOCAL_ENV"' EXIT

  pnpm build
  rm -f "$LOCAL_ENV"
  trap - EXIT
else
  say "跳过前端构建"
  if [ ! -d "$STATIC_DIR" ]; then
    echo "--skip-frontend 需要 static/ 里已有前端产物，但目录不存在：$STATIC_DIR" >&2
    exit 1
  fi
fi

# ---------- 2. 前端产物落到后端 static ----------
if [ "$SKIP_FRONTEND" -eq 0 ]; then
  say "拷贝前端产物到后端 static/（运行时按 classpath:/static 提供）"
  [ -d "$FRONTEND_DIR/dist" ] || { echo "前端构建产物不存在：$FRONTEND_DIR/dist" >&2; exit 1; }
  # 预先压缩的 .gz 在 Spring Boot 默认配置下不会被使用，白占 jar 体积
  find "$FRONTEND_DIR/dist" -name '*.gz' -delete
  rm -rf "$STATIC_DIR"
  mkdir -p "$STATIC_DIR"
  cp -r "$FRONTEND_DIR/dist/." "$STATIC_DIR/"
  cleanup_static() { rm -rf "$STATIC_DIR"; }
  trap cleanup_static EXIT
fi

# ---------- 3. 打 jar ----------
say "打包后端（跳过测试）"
cd "$BACKEND_DIR"
mvn -pl "$START_MODULE" -am -DskipTests package

# ---------- 4. 校验产物 ----------
say "校验 jar"
[ -f "$JAR" ] || { echo "未找到产物：$JAR" >&2; exit 1; }
SIZE_MB=$(( $(wc -c < "$JAR") / 1024 / 1024 ))
if "$JAVA_HOME/bin/jar" tf "$JAR" | grep -q "BOOT-INF/classes/static/index.html"; then
  echo "  ✅ jar 内含前端入口 static/index.html"
else
  echo "  ❌ jar 内没有 static/index.html，单 jar 部署会白屏" >&2
  exit 1
fi
echo "  ✅ 产物：$JAR（${SIZE_MB} MB）"
echo "  ✅ 启动：java -jar \"$JAR\" --server.port=8080"
echo "  ✅ 访问：http://localhost:8080$CONTEXT_PATH/"

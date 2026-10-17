#!/usr/bin/env bash
#
# medical-valley 数据库一键初始化脚本
#
# 作用：创建数据库（如不存在）并执行 mysql_bootstrap.sql，完成建库建表 + 种子数据。
# 注意：bootstrap 会 DROP 并重建业务表，仅用于全新安装；存量库升级请用 migration_*.sql。
#
# 用法：
#   ./init.sh                      # 交互式确认，使用默认连接 127.0.0.1:3306 root
#   使用测试库名称：DB_NAME=medical_valley_test ./init.sh
#   指定连接参数：DB_HOST=... DB_PORT=... DB_USER=... DB_PASSWORD=... DB_NAME=... ./init.sh
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BOOTSTRAP_SQL="${SCRIPT_DIR}/mysql_bootstrap.sql"

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_USER="${DB_USER:-root}"
DB_NAME="${DB_NAME:-medical_valley}"
# 密码优先读环境变量；未设置且终端可交互时提示输入（不回显）
if [[ -z "${DB_PASSWORD:-}" ]]; then
    if [[ -t 0 ]]; then
        read -r -s -p "MySQL 密码（用户 ${DB_USER}）: " DB_PASSWORD
        echo
    else
        DB_PASSWORD=""
    fi
fi

# 检查 mysql 客户端
if ! command -v mysql >/dev/null 2>&1; then
    echo "错误：未找到 mysql 客户端，请先安装 MySQL client 并加入 PATH。" >&2
    exit 1
fi

MYSQL_ARGS=(-h"${DB_HOST}" -P"${DB_PORT}" -u"${DB_USER}")
# 通过环境变量传密码，避免出现在进程列表中
export MYSQL_PWD="${DB_PASSWORD}"

echo "连接信息：${DB_USER}@${DB_HOST}:${DB_PORT}，目标库：${DB_NAME}"

# 连通性检查
if ! mysql "${MYSQL_ARGS[@]}" -e "SELECT 1;" >/dev/null 2>&1; then
    echo "错误：无法连接 MySQL，请检查连接信息和密码。" >&2
    exit 1
fi

# 若目标库已有业务表，提示确认（防止误覆盖存量数据）
EXISTING_TABLES=$(mysql "${MYSQL_ARGS[@]}" -N -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '${DB_NAME}' AND table_name LIKE 'mv\_%';" 2>/dev/null || echo 0)
if [[ "${EXISTING_TABLES}" != "0" ]]; then
    echo "警告：数据库 ${DB_NAME} 已存在 ${EXISTING_TABLES} 张业务表，继续执行将 DROP 重建，数据会丢失！"
    if [[ -t 0 ]]; then
        read -r -p "确认继续？[y/N] " CONFIRM
        [[ "${CONFIRM}" == "y" || "${CONFIRM}" == "Y" ]] || { echo "已取消。"; exit 0; }
    else
        echo "非交互环境且目标库非空，已中止。如需强制执行请先清空该库。" >&2
        exit 1
    fi
fi

# 建库 + 执行 bootstrap
mysql "${MYSQL_ARGS[@]}" -e \
    "CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;"
mysql "${MYSQL_ARGS[@]}" "${DB_NAME}" < "${BOOTSTRAP_SQL}"

# 简单校验：表数量 + 字典数据量
TABLE_COUNT=$(mysql "${MYSQL_ARGS[@]}" -N -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '${DB_NAME}' AND table_name LIKE 'mv\_%';")
DICT_COUNT=$(mysql "${MYSQL_ARGS[@]}" -N -e "SELECT COUNT(*) FROM \`${DB_NAME}\`.mv_dict;")
ENTERPRISE_COUNT=$(mysql "${MYSQL_ARGS[@]}" -N -e "SELECT COUNT(*) FROM \`${DB_NAME}\`.mv_enterprise;")

echo "初始化完成："
echo "  业务表数量：${TABLE_COUNT}（预期 24）"
echo "  字典数据：${DICT_COUNT} 行（预期 53）"
echo "  企业种子数据：${ENTERPRISE_COUNT} 条（预期 60）"

if [[ "${TABLE_COUNT}" != "24" || "${DICT_COUNT}" != "53" || "${ENTERPRISE_COUNT}" != "60" ]]; then
    echo "警告：校验结果与预期不一致，请检查 ${BOOTSTRAP_SQL} 执行输出。" >&2
    exit 1
fi

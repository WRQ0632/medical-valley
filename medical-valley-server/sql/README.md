# MySQL 初始化说明

这套脚本面向当前园区管理平台后端原型，先解决两个问题：

1. 把现有内存模型落成 MySQL 表结构
2. 一次性生成可用于联调和页面展示的随机数据

## 文件

- `mysql_bootstrap.sql`

## 适用环境

- MySQL `8.0+`
- 字符集建议 `utf8mb4`

脚本里使用了 `WITH RECURSIVE` 生成随机种子数据，所以不建议在 MySQL 5.7 上执行。

## 导入方式

先创建数据库：

```sql
CREATE DATABASE medical_valley
DEFAULT CHARACTER SET utf8mb4
DEFAULT COLLATE utf8mb4_unicode_ci;
```

然后导入：

```bash
mysql -uroot -p medical_valley < medical-valley-server/sql/mysql_bootstrap.sql
```

## 导入后数据规模

- `mv_enterprise`: 60 条
- `mv_space`: 120 条
- `mv_apply_record`: 80 条
- `mv_contract`: 90 条
- `mv_parking_space`: 180 条
- `mv_repair_order`: 100 条
- `mv_notice`: 36 条
- `mv_admin_user`: 18 条
- `mv_feedback`: 100 条

## 当前表与前端模块对应关系

- 企业管理: `mv_enterprise`
- 场地管理: `mv_space`
- 入驻申请: `mv_apply_record`
- 合同管理: `mv_contract`
- 车位管理: `mv_parking_space`
- 报修管理: `mv_repair_order`
- 公告通知: `mv_notice`
- 管理员管理: `mv_admin_user`
- 建议反馈: `mv_feedback`

## 下一步建议

你把这套数据导入完成后，下一步最合理的是：

1. 把 `ParkDataStore` 的内存数据替换成 MyBatis / MyBatis-Plus 查询
2. 先打通 `enterprise`、`dashboard`、`contract` 三个模块
3. 再补登录表和真实权限表

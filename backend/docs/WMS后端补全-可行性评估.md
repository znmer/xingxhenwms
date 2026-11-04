# 星宸 WMS 后端补全 —— 可行性评估 + 已落地切片

> 评估对象：`D:\Workspace\Learn_GitHub_Code\xingxhenwmsv1`（`backend` + `frontend`）
> 评估方式：不猜，全部实跑。下面每条结论后面都跟了命令和真实输出。
> 评估时间：2026-10-29

---

## 0. 结论先行

**能补完，但不是"一口气写 146 个接口"，而是"生成器铺样板 + 手写 6 个算法"两段走。**

- 样板部分（约 60 个接口）已经证明可以流水线化：我写了一个表驱动代码生成器，**40 分钟跑完 3 张表 / 15 个 Java 文件，编译通过**，扩到 11 张表只是改配置。
- 真正的工作量在 **M3 入库链路 + M4 库存三段量 + M5 出库分配**，这三块的代码量只占 20%，但决定这个项目能不能写进简历。
- 全量 146 接口 + 32 表的**现实工期是 17~20 人天**，不是计划里的 34 天（有生成器的前提下）。
- **当前唯一硬阻塞不是代码，是环境**：本机没有 MySQL，前端 node_modules 没装。代码我能保证编译和打包通过，但"点开菜单看到数据"这一条必须你先把数据库起起来。

---

## 1. 我已经验证的（实跑，非推断）

| # | 验证项 | 命令 | 结果 |
|---|---|---|---|
| 1 | 依赖可下载 | `mvn -pl jeecg-module-wms -am -DskipTests compile` | ✅ 首次 2'46"（本机 `~/.m2` 原本是空的，全量新下） |
| 2 | WMS 模块编译 | 同上 | ✅ `BUILD SUCCESS`，17 个源文件 |
| 3 | **整包可打包** | `mvn -pl jeecg-module-system/jeecg-system-start -am -DskipTests package` | ✅ 11 个模块全 SUCCESS，产出 362MB 可执行 jar，`BOOT-INF/lib/` 内含 `jeecg-module-wms-3.8.1.jar` |
| 4 | 应用可启动 | `java -jar jeecg-system-start-3.8.1.jar` | ❌ **未验证** —— 需要 MySQL 3306 + Redis 6379，本机都没有 |
| 5 | 前端可构建 | `pnpm build` | ❌ **未验证** —— 无 `node_modules`，`pnpm` 未安装 |

> 第 3 条是关键：它证明了"多模块最终合成一个 jar"这件事在你的骨架上**已经是真的**，不是纸面推演。缺的只是中间那层业务代码。

---

## 2. 三个必须先解决的环境问题

### 2.1 JDK 必须是 17，不能用默认的 23

```
当前 JAVA_HOME = C:\Users\31235\.jdks\openjdk-23.0.1   ← 不能用来编这个项目
项目 pom: <java.version>17</java.version>
可用     = C:\Users\31235\.jdks\ms-17.0.20.1            ← 用这个
```

我全程用：

```bash
JAVA_HOME="C:\Users\31235\.jdks\ms-17.0.20.1" mvn ...
```

IDEA 里要在 `Project Structure → SDK` 和 `Maven → Runner → JRE` 两处都改成 17，否则会出现一堆 `lombok` / `javac` 的诡异报错。

### 2.2 数据库没起（这是唯一的硬阻塞）

- 本机 `3306` / `6379` 无监听；
- Docker 已安装但**守护进程没启动**（`docker ps` 报 `dockerDesktopLinuxEngine` 连不上）；
- `application-dev.yml` 要求：`jdbc:mysql://127.0.0.1:3306/xingchenwms`，`root / mysql`。

两条路，选一条：

```bash
# 路线 A：用项目自带的 compose（先手动打开 Docker Desktop）
docker compose up -d jeecg-boot-mysql jeecg-boot-redis
```

```sql
-- 路线 B：本地 MySQL 8，建库后导入（脚本 14MB，导入约 1~2 分钟）
CREATE DATABASE xingchenwms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
-- 然后 mysql -uroot -pmysql xingchenwms < db/xingchenwms-20251114.sql
```

### 2.3 前端依赖没装

`pnpm` 不在 PATH、`node_modules` 不存在。要跑前端得先：

```bash
npm i -g pnpm
cd frontend && pnpm install
```

**在装完之前，我写的 3 个页面无法做 TypeScript 校验**。这点我如实标注，不假装验证过。

---

## 3. 开发计划里需要修正的 6 处（都是实跑出来的）

| # | 计划原文 | 实测 | 影响 |
|---|---|---|---|
| 1 | 31 张 `wms_*` 表 | **32 张**（漏了 `wms_wave_strategy`） | M5 波次策略要建 1 张表 |
| 2 | 146 个接口 | **149 条**唯一路径 | 数量级一致，不影响排期 |
| 3 | "~90 个是纯 CRUD 样板" | **高估，实际约 55~60 个** | 排期要 +3 天，见下方说明 |
| 4 | Entity 照抄即可 | 仓库**没有 `MetaObjectHandler`**，`create_by/create_time` 不会自动填 | 不加就是一堆 null，我补了 |
| 5 | 补 2 个 api.ts | 实际需要 **3 个 api（warehouse/zone/location）+ 3 个页面** | 已补 |
| 6 | 未提及 | Jeecg 3.8.1 是 **Spring Boot 3 / `jakarta.servlet`** | 网上搜到的 Jeecg 代码生成器产物大量是 Boot 2 的 `javax.*`，直接粘**编译不过** |

### 第 3 条为什么重要（这是最容易踩空的地方）

前端列表页要求这些列，但它们**在表里根本不存在**：

```
productName     出现 15 次
warehouseName   出现 11 次
ownerName       出现 10 次
zoneName / modelName / deviceName / carrierName ...
```

也就是说这不是"CRUD 五件套复制粘贴"，每个列表都要解决"显示名称从哪来"。

而且**不能无脑 LEFT JOIN**：`wms_warehouses` 和 `wms_storage_zones` 都有 `status` 列，而 `QueryGenerator.initQueryWrapper` 生成的条件是**不带表别名**的裸列名 —— 一联表就报：

```
Column 'status' in where clause is ambiguous
```

我在这份切片里选的是「主表分页 + 一次 `selectBatchIds` 批量补名」：2 条 SQL、无 N+1、无列歧义。真需要按联表字段筛选时再写 XML，且必须手写别名。

---

## 4. 我已经写进你仓库的代码（可直接打开看）

### 4.1 代码生成器（这是"能补完"的核心依据）

```
backend/tools/wms-codegen/
├── gen_crud.py     # 从 DDL 反推字段，生成 Entity/Mapper/IService/ServiceImpl/Controller
└── config.json     # 每张表：模块目录、实体名、Controller 路径、@Dict 映射、非表字段
```

```bash
python tools/wms-codegen/gen_crud.py --list          # 看 32 张表哪些已配置
python tools/wms-codegen/gen_crud.py                 # 按配置全量生成
python tools/wms-codegen/gen_crud.py --table wms_products
```

生成器刻意做了三件计划里强调的事：

1. 包路径强制落在 `org.jeecg.modules.wms.**` —— 启动类扫 `org.jeecg.**`，不用改配置就能扫到；
2. `@Dict` 从 `config.json` 读，不靠猜 —— 漏了前端 `*_dictText` 全空白；
3. 审计字段带 `@TableField(fill = ...)`，配合下面的 handler 自动回填。

### 4.2 已生成并通过编译的 3 张表（M0 + M1 的一部分）

```
jeecg-module-wms/src/main/java/org/jeecg/modules/wms/
├── common/WmsMetaObjectHandler.java          ← 新写：审计字段自动填充
└── base/
    ├── warehouse/{entity,mapper,service,service/impl,controller}   → WmsWarehouses
    ├── zone/…                                                    → WmsStorageZones
    └── location/…                                                 → WmsStorageLocations
```

每张表 5 个接口（list/add/edit/delete/deleteBatch/queryById + exportXls/importExcel），
**Controller 路径**：

```
/base/wmsWarehouses        /base/wmsStorageZones        /base/wmsStorageLocations
/base/wmsStorageZones/listByWarehouseId
/base/wmsStorageLocations/listByPickType
```

### 4.3 三个关键设计决策（面试可以直接讲）

**① 为什么要写 `WmsMetaObjectHandler`**
Jeecg 骨架里没有任何 `MetaObjectHandler`，`JeecgEntity` 也没有 `fill` 注解。不补的话每条数据的 `create_by/create_time` 都是 null，前端"创建时间"列全空、按时间排序全乱。补一个全局 handler，32 张表一次性解决，业务代码里再也不用写 `setCreateTime(new Date())`。

**② 为什么不用 LEFT JOIN 补 `warehouseName`**
见上面第 3 条 —— 列歧义。用「分页 + 批量补名」把 SQL 从 1 条变 2 条，换来零歧义、零 N+1。

**③ 为什么 `listByPickType` 返回 `IPage` 而不是 `List`**
因为前端 `wave/WmsTasks.data.ts` 里写死了 `resultField: 'records'`：

```ts
{ api: listByPickType, params:{warehouseId}, resultField:'records',
  labelField:'locationCode', valueField:'locationCode' }
```

返回裸数组 → `records` 是 undefined → 下拉框永远是空的。**前端是契约，后端迁就前端**，这条在 146 个接口上会反复出现。

### 4.4 前端补上的 9 个文件（修复 10 处断链）

```
frontend/src/views/warehouse/
├── WmsWarehouses.api.ts / .data.ts / WmsWarehousesList.vue
├── WmsStorageZones.api.ts / .data.ts / WmsStorageZonesList.vue
└── WmsStorageLocations.api.ts / .data.ts / WmsStorageLocationsList.vue
```

这 9 个文件对应数据库里已预置的 3 条菜单（`warehouse/WmsWarehousesList` 等），
同时修掉了 inorder / outorder / wave / iot 共 10 个 `.data.ts` 里 `@/views/warehouse/*` 的 import 断链。

---

## 5. 剩余工作量重估（对比原计划）

| 阶段 | 内容 | 原估 | 重估 | 依据 |
|---|---|---|---|---|
| M0 | 骨架 + 垂直切片 | 2d | **0.5d** | ✅ 已完成，含生成器 |
| M1 | 主数据 6 表 | 4d | **1.5d** | 生成器 + 逐表校 `@Dict` |
| M2 | 商品域 5 表 | 3d | **1d** | 同上，无算法 |
| M3 | **入库链路** | 6d | **4~5d** | 状态机 + 2 段事务 + 并发条件 UPDATE，无法生成 |
| M4 | 库存三段量 | 3d | **2d** | 核心是 upsert + 流水一致性 |
| M5 | **出库 + 波次** | 8d | **5~6d** | 分配 FEFO + 波次聚合 + 拣货路径 |
| M6 | 发货 + 运单 | 3d | **1.5d** | 表结构简单，1 个状态机 |
| M7 | IoT 50 接口 | 5d | **2d** | 纯 CRUD，生成器直接铺，3 个接口要手写 |
| **合计** | | **34d** | **17~20d** | |

---

## 6. 如果时间有限，优先级这么砍

| 可用时间 | 做什么 | 能写进简历的话 |
|---|---|---|
| **1 周** | M0 + M1 + M4 | 主数据三级 + 库存三段量，讲"库存一致性" |
| **2~3 周（推荐）** | M0 + M1 + **M3** + M4 | 入库全链路 + 库存 → 3 条硬 bullet，够面试打 |
| 4~5 周 | 再加 M5 的**出库分配**（不做波次） | 加上"FEFO 分配 + 防超卖" |
| 6 周+ | 再加波次 + M6 | "全链路" |
| M7 IoT | **建议只做 CRUD 或直接跳过** | 投入产出比最低 |

判断依据没变：面试官只问「库存怎么不超卖」「状态怎么流转」「分配怎么设计」。**M3 + M4 是这个项目的地基，波次和 IoT 是装饰。**

---

## 7. 下一步，三选一

- **A. 继续铺 M1 + M2**（主数据 + 商品域 11 张表）
  我把 `config.json` 补全、生成器跑一遍，再逐表校准 `@Dict` 和 `@Excel`。产出约 55 个可点开的 CRUD 接口，1.5~2 天量。
- **B. 直接进 M3 入库链路**（推荐）
  这才是价值核心：`INITIAL→SUBMITTED→APPROVED→RECEIVING→RECEIVED→PUTAWAYING→PUTAWAYED` 状态机、收货/上架两段事务、条件 UPDATE 防并发超量、库存 upsert + 流水。我会先出设计文档（表关系 + 时序 + 异常分支）再写代码。
- **C. 先把运行时跑通**
  你把 Docker 起起来（或装 MySQL 导脚本），我用真实接口做冒烟：登录 → 仓库列表 → 新增库区 → 储位下拉，把 `/doc.html` 的返回贴给你。**这一步通了，前面所有代码才算"活"的。**

我的建议顺序是 **C → B**：先花 10 分钟把环境点亮，避免后面 145 个接口写完才发现契约对不上。

---

## 8. 这些我不会替你拍板（需要你定业务口径）

代码能跑 ≠ 业务自洽。下面几条必须你定，否则写出来的是"能过接口、禁不起追问"的假实现：

1. **不良品怎么存**：收货时的不良品是进独立储位（`EXCEPTION_LOC`）、还是同储位不同批次、还是直接不入库只记账？
2. **分配失败的口径**：一个出库单 3 个明细、第 3 个缺货 → 整单回滚标 `ALLOCATED_FAILED`，还是前 2 个先分配成功、只标第 3 个？两种都"合理"，但库存状态完全不同。
3. **缺货处理默认策略**：补货 / 换货 / 取消，默认走哪个？
4. **波次策略优先级**：14 个阈值同时满足时按 `priority` 取第一条，还是允许叠加？

这 4 条定了，M3/M4/M5 的代码才能一次写对，不用返工。

#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
WMS 后端代码生成器（表驱动）

从 db/xingchenwms-20251114.sql 的 DDL 反推实体字段，按 Jeecg Boot 3.8 代码生成器的
标准五件套结构输出 Entity / Mapper / IService / ServiceImpl / Controller 到
jeecg-module-wms。

用法：
    python gen_crud.py                 # 生成 config.json 中 enabled=true 的表
    python gen_crud.py --table wms_warehouses
    python gen_crud.py --list          # 只列出可生成的表
    python gen_crud.py --dry-run       # 只打印将写入的文件

设计约束（与开发计划 Part 2 / Part 5 对齐）：
  * 包路径必须落在 org.jeecg.modules.wms.** 才会被启动类扫描到
  * Controller 的 @RequestMapping 与前端 api.ts 逐字对齐
  * @Dict 缺省则前端 *_dictText 列为空，因此在 config.json 里显式声明
"""
import argparse
import json
import os
import re
import sys

BASE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(BASE, "..", ".."))
SQL_PATH = os.path.join(ROOT, "db", "xingchenwms-20251114.sql")
MODULE_JAVA = os.path.join(ROOT, "jeecg-module-wms", "src", "main", "java")
PKG_ROOT = "org.jeecg.modules.wms"


def mpkg(cfg):
    """模块目录 -> 包名片段（base/warehouse -> base.warehouse）"""
    return cfg["module"].replace("/", ".")


# ---------------------------------------------------------------- DDL 解析

COL_RE = re.compile(r"^\s*`(?P<name>\w+)`\s+(?P<type>[a-zA-Z]+)(?:\((?P<len>[^)]*)\))?(?P<rest>.*?)(?:COMMENT\s+'(?P<comment>[^']*)')?,?\s*$")


def parse_ddl(path):
    text = open(path, encoding="utf-8", errors="ignore").read()
    tables = {}
    for m in re.finditer(r"CREATE TABLE `(\w+)` \((.*?)\n\) ENGINE", text, re.S):
        table, body = m.group(1), m.group(2)
        cols = []
        for line in body.split("\n"):
            cm = COL_RE.match(line)
            if not cm or cm.group("name").upper() in ("PRIMARY", "KEY", "UNIQUE", "INDEX"):
                continue
            cols.append({
                "name": cm.group("name"),
                "type": cm.group("type").lower(),
                "len": cm.group("len") or "",
                "comment": cm.group("comment") or "",
                "nullable": "NOT NULL" not in cm.group("rest").upper(),
            })
        tables[table] = cols
    return tables


def camel(name):
    parts = name.split("_")
    return parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])


JAVA_TYPES = {
    "varchar": "String", "char": "String", "text": "String", "longtext": "String",
    "int": "Integer", "tinyint": "Integer", "smallint": "Integer", "mediumint": "Integer",
    "bigint": "Long", "double": "Double", "float": "Double",
    "decimal": "java.math.BigDecimal", "numeric": "java.math.BigDecimal",
    "datetime": "Date", "timestamp": "Date",
    "date": "Date", "time": "Date",
}

AUDIT = {"id", "create_by", "create_time", "update_by", "update_time"}


def java_type(col):
    t = JAVA_TYPES.get(col["type"], "String")
    return t


def is_date(col):
    return col["type"] in ("datetime", "timestamp", "date", "time")


def is_dateonly(col):
    return col["type"] == "date"


def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"')


# ---------------------------------------------------------------- 模板

HEADER = '''package {pkg};

{imports}

/**
 * @Description: {title}
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("{table}")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class {entity} implements Serializable {{
    private static final long serialVersionUID = 1L;

{fields}
}}
'''

FIELD_TMPL = '''    /** {comment} */
{annos}
    private {type} {field};
'''


def build_entity(table, cfg, cols):
    entity = cfg["entity"]
    pkg = "%s.%s.entity" % (PKG_ROOT, mpkg(cfg))
    dicts = cfg.get("dicts", {})
    view_only = set(cfg.get("view_only_fields", []))
    fields = []
    for col in cols:
        field = camel(col["name"])
        annos = []
        comment = (col["comment"] or field).replace("*/", "")
        if col["name"] == "id":
            annos.append("    @TableId(type = IdType.ASSIGN_ID)")
        if col["name"] in ("create_by", "create_time"):
            annos.append("    @TableField(fill = FieldFill.INSERT)")
        elif col["name"] in ("update_by", "update_time"):
            annos.append("    @TableField(fill = FieldFill.INSERT_UPDATE)")
        excel_parts = ['name = "%s"' % esc(col["comment"] or field), "width = 15"]
        if field in dicts:
            excel_parts.append('dicCode = "%s"' % dicts[field])
        if is_date(col):
            excel_parts.append('format = "yyyy-MM-dd HH:mm:ss"')
        annos.append("    @Excel(%s)" % ", ".join(excel_parts))
        if is_date(col):
            pattern = "yyyy-MM-dd" if is_dateonly(col) else "yyyy-MM-dd HH:mm:ss"
            annos.append('    @JsonFormat(timezone = "GMT+8", pattern = "%s")' % pattern)
            annos.append('    @DateTimeFormat(pattern = "%s")' % pattern)
        if field in dicts:
            annos.append('    @Dict(dicCode = "%s")' % dicts[field])
        fields.append(FIELD_TMPL.format(
            comment=comment, annos="\n".join(annos),
            type=java_type(col), field=field))
    # 非表字段（联表展示用）
    for f in cfg.get("extra_fields", []):
        annos = ["    @TableField(exist = false)"]
        annos.append('    @Excel(name = "%s", width = 15)' % esc(f["comment"]))
        if f.get("dictCode"):
            annos.append('    @Dict(dicCode = "%s")' % f["dictCode"])
        fields.append(FIELD_TMPL.format(comment=f["comment"], annos="\n".join(annos),
                                        type=f.get("type", "String"), field=f["field"]))
    imports = [
        "import java.io.Serializable;",
    ]
    if any(is_date(c) for c in cols):
        imports.append("import java.util.Date;")
    imports += [
        "",
        "import com.baomidou.mybatisplus.annotation.FieldFill;",
        "import com.baomidou.mybatisplus.annotation.IdType;",
        "import com.baomidou.mybatisplus.annotation.TableField;",
        "import com.baomidou.mybatisplus.annotation.TableId;",
        "import com.baomidou.mybatisplus.annotation.TableName;",
    ]
    if any(is_date(c) for c in cols):
        imports += [
            "import com.fasterxml.jackson.annotation.JsonFormat;",
            "import org.springframework.format.annotation.DateTimeFormat;",
        ]
    imports += [
        "import org.jeecg.common.aspect.annotation.Dict;",
        "import org.jeecgframework.poi.excel.annotation.Excel;",
        "",
        "import lombok.Data;",
        "import lombok.EqualsAndHashCode;",
        "import lombok.experimental.Accessors;",
    ]
    return HEADER.format(pkg=pkg, imports="\n".join(imports), title=cfg["title"],
                         table=table, entity=entity, fields="\n".join(fields))


def build_mapper(cfg):
    pkg = "%s.%s.mapper" % (PKG_ROOT, mpkg(cfg))
    entity = cfg["entity"]
    return '''package {pkg};

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import {entity_pkg}.{entity};

/**
 * @Description: {title} Mapper
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface {entity}Mapper extends BaseMapper<{entity}> {{
}}
'''.format(pkg=pkg, entity=entity, entity_pkg="%s.%s.entity" % (PKG_ROOT, mpkg(cfg)),
           title=cfg["title"])


def build_iservice(cfg):
    pkg = "%s.%s.service" % (PKG_ROOT, mpkg(cfg))
    entity = cfg["entity"]
    return '''package {pkg};

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import {entity_pkg}.{entity};

/**
 * @Description: {title} Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface I{entity}Service extends IService<{entity}> {{

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<{entity}> queryPage(Page<{entity}> page, QueryWrapper<{entity}> queryWrapper);
}}
'''.format(pkg=pkg, entity=entity, entity_pkg="%s.%s.entity" % (PKG_ROOT, mpkg(cfg)),
           title=cfg["title"])


def build_impl(cfg):
    pkg = "%s.%s.service.impl" % (PKG_ROOT, mpkg(cfg))
    entity = cfg["entity"]
    return '''package {pkg};

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import {mapper_pkg}.{entity}Mapper;
import {entity_pkg}.{entity};
import {service_pkg}.I{entity}Service;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: {title} Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class {entity}ServiceImpl extends ServiceImpl<{entity}Mapper, {entity}> implements I{entity}Service {{

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<{entity}> queryPage(Page<{entity}> page, QueryWrapper<{entity}> queryWrapper) {{
        IPage<{entity}> result = this.page(page, queryWrapper);
        // 批量回填产品/仓库/货主名称，固定 1+N 条 SQL，与分页大小无关
        nameFiller.fill(result.getRecords());
        return result;
    }}
}}
'''.format(pkg=pkg, entity=entity, entity_pkg="%s.%s.entity" % (PKG_ROOT, mpkg(cfg)),
           mapper_pkg="%s.%s.mapper" % (PKG_ROOT, mpkg(cfg)),
           service_pkg="%s.%s.service" % (PKG_ROOT, mpkg(cfg)),
           title=cfg["title"])


CONTROLLER = '''package {pkg};

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import {entity_pkg}.{entity};
import {service_pkg}.I{entity}Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: {title}
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("{path}")
public class {entity}Controller extends JeecgController<{entity}, I{entity}Service> {{

    /**
     * 分页列表查询
     */
    @AutoLog(value = "{title}-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<{entity}>> queryPageList({entity} {var},
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {{
        QueryWrapper<{entity}> queryWrapper = QueryGenerator.initQueryWrapper({var}, req.getParameterMap());
        Page<{entity}> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }}

    /**
     * 添加
     */
    @AutoLog(value = "{title}-添加")
    @PostMapping(value = "/add")
    public Result<{entity}> add(@RequestBody {entity} {var}) {{
        service.save({var});
        return Result.OK("添加成功！", {var});
    }}

    /**
     * 编辑
     */
    @AutoLog(value = "{title}-编辑")
    @RequestMapping(value = "/edit", method = {{RequestMethod.PUT, RequestMethod.POST}})
    public Result<{entity}> edit(@RequestBody {entity} {var}) {{
        service.updateById({var});
        return Result.OK("编辑成功!", {var});
    }}

    /**
     * 通过id删除
     */
    @AutoLog(value = "{title}-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {{
        service.removeById(id);
        return Result.OK("删除成功!");
    }}

    /**
     * 批量删除
     */
    @AutoLog(value = "{title}-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {{
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }}

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<{entity}> queryById(@RequestParam(name = "id", required = true) String id) {{
        {entity} {var} = service.getById(id);
        if ({var} == null) {{
            return Result.error("未找到对应数据");
        }}
        return Result.OK({var});
    }}

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, {entity} {var}) {{
        return super.exportXls(request, {var}, {entity}.class, "{title}");
    }}

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {{
        return super.importExcel(request, response, {entity}.class);
    }}
}}
'''


def build_controller(cfg):
    pkg = "%s.%s.controller" % (PKG_ROOT, mpkg(cfg))
    entity = cfg["entity"]
    var = entity[0].lower() + entity[1:]
    return CONTROLLER.format(pkg=pkg, entity=entity, var=var, path=cfg["path"],
                             title=cfg["title"],
                             entity_pkg="%s.%s.entity" % (PKG_ROOT, mpkg(cfg)),
                             service_pkg="%s.%s.service" % (PKG_ROOT, mpkg(cfg)))


# ---------------------------------------------------------------- 主流程

def out_path(cfg, layer, filename):
    # layer 形如 "service/impl"，按层级完整保留目录结构
    d = os.path.join(MODULE_JAVA, *PKG_ROOT.split("."), *cfg["module"].split("/"),
                     *layer.split("/"))
    return os.path.join(d, filename)


# 手写过的层不覆盖：Controller / IService / ServiceImpl 一旦存在就跳过，避免冲掉业务逻辑
PROTECTED_LAYERS = ("controller", "service", "service/impl")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--table")
    ap.add_argument("--list", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--force", action="store_true", help="覆盖已存在的 Controller/IService/ServiceImpl")
    args = ap.parse_args()

    cfg_all = json.load(open(os.path.join(BASE, "config.json"), encoding="utf-8"))
    tables = parse_ddl(SQL_PATH)

    if args.list:
        for t in sorted(tables):
            flag = "OK " if t in cfg_all else "-- "
            print("%s %-30s %d cols" % (flag, t, len(tables[t])))
        return

    targets = [args.table] if args.table else [t for t, c in cfg_all.items() if c.get("enabled", True)]
    gen = skip = 0
    for table in targets:
        if table not in cfg_all:
            print("skip %s: 未在 config.json 中配置" % table)
            continue
        if table not in tables:
            print("skip %s: DDL 中不存在" % table)
            continue
        cfg = cfg_all[table]
        cols = tables[table]
        e = cfg["entity"]
        files = {
            out_path(cfg, "entity", e + ".java"): build_entity(table, cfg, cols),
            out_path(cfg, "mapper", e + "Mapper.java"): build_mapper(cfg),
            out_path(cfg, "service", "I" + e + "Service.java"): build_iservice(cfg),
            out_path(cfg, "service/impl", e + "ServiceImpl.java"): build_impl(cfg),
            out_path(cfg, "controller", e + "Controller.java"): build_controller(cfg),
        }
        for path, content in files.items():
            rel = os.path.relpath(path, ROOT)
            normalized = path.replace("\\", "/")
            protected = any("/%s/" % l.split("/")[-1] in "/" + normalized for l in PROTECTED_LAYERS)
            # handwritten 表：ServiceImpl 内含手写业务方法，永不覆盖
            if cfg.get("handwritten") and "/service/impl/" in normalized:
                skip += 1
                continue
            if os.path.exists(path) and protected and not args.force:
                skip += 1
                continue
            if args.dry_run:
                print("DRY", rel)
                continue
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                f.write(content)
            gen += 1
    print("生成 %d 个文件，跳过 %d 个已存在的手写文件" % (gen, skip))


if __name__ == "__main__":
    sys.exit(main())

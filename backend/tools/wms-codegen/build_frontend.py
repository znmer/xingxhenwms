#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
生成 goods 模块前端三件套（api.ts / data.ts / List.vue）。

后端 7 张商品主数据表的 Controller 已由 gen_crud.py 生成，
但前端 src/views/goods 目录整体缺失（菜单已预置却点不进去），
这里按项目既有页面风格补齐，字段从 DDL 反推。
"""
import json
import os
import re

BASE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(BASE, "..", "..", ".."))
SQL_PATH = os.path.join(ROOT, "xincheng-wms-java-course", "db", "xingchenwms-20251114.sql")
VIEWS = os.path.join(ROOT, "xingchen-wms-vue-course", "src", "views", "goods")

AUDIT = {"id", "create_by", "create_time", "update_by", "update_time", "sys_org_code", "tenant_id"}

PAGES = {
    "wms_cargo_owners": "货主",
    "wms_carrier": "承运商",
    "wms_packaging_material": "包材",
    "wms_product_brand": "商品品牌",
    "wms_product_categories": "商品类别",
    "wms_product_images": "商品图片",
    "wms_products": "商品",
}

COL_RE = re.compile(
    r"^\s*`(?P<name>\w+)`\s+(?P<type>[a-zA-Z]+)(?:\((?P<len>[^)]*)\))?(?P<rest>.*?)(?:COMMENT\s+'(?P<comment>[^']*)')?,?\s*$")


def parse_ddl(path):
    text = open(path, encoding="utf-8", errors="ignore").read()
    tables = {}
    for m in re.finditer(r"CREATE TABLE `(\w+)` \((.*?)\n\) ENGINE", text, re.S):
        cols = []
        for line in m.group(2).split("\n"):
            cm = COL_RE.match(line)
            if not cm or cm.group("name").upper() in ("PRIMARY", "KEY", "UNIQUE", "INDEX"):
                continue
            cols.append({
                "name": cm.group("name"),
                "type": cm.group("type").lower(),
                "comment": (cm.group("comment") or "").strip(),
                "nullable": "NOT NULL" not in cm.group("rest").upper(),
            })
        tables[m.group(1)] = cols
    return tables


def camel(name):
    parts = name.split("_")
    return parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])


def label_of(col):
    text = col["comment"] or camel(col["name"])
    return text.replace("'", "").replace("（", "(").replace("）", ")")


def is_date(col):
    return col["type"] in ("datetime", "timestamp", "date")


def is_number(col):
    return col["type"] in ("int", "tinyint", "smallint", "mediumint", "bigint",
                           "decimal", "double", "float", "numeric")


def build_api(entity, path, title):
    return '''import { defHttp } from '/@/utils/http/axios';
import { useMessage } from '/@/hooks/web/useMessage';

const { createConfirm } = useMessage();

enum Api {
  list = '%(path)s/list',
  save = '%(path)s/add',
  edit = '%(path)s/edit',
  deleteOne = '%(path)s/delete',
  deleteBatch = '%(path)s/deleteBatch',
  importExcel = '%(path)s/importExcel',
  exportXls = '%(path)s/exportXls',
}

export const getExportUrl = Api.exportXls;
export const getImportUrl = Api.importExcel;

export const list = (params) => defHttp.get({ url: Api.list, params });

export const saveOrUpdate = (params, isUpdate) => {
  const url = isUpdate ? Api.edit : Api.save;
  return defHttp.post({ url, params });
};

export const deleteOne = (params, handleSuccess) => {
  return defHttp.delete({ url: Api.deleteOne, params }, { joinParamsToUrl: true }).then(() => {
    handleSuccess();
  });
};

export const batchDelete = (params, handleSuccess) => {
  createConfirm({
    title: '确认删除',
    content: '是否删除选中数据',
    okText: '确认',
    cancelText: '取消',
    onOk: () => {
      return defHttp.delete({ url: Api.deleteBatch, data: params }, { joinParamsToUrl: true }).then(() => {
        handleSuccess();
      });
    },
  });
};
''' % {"path": path, "entity": entity, "title": title}


def build_data(entity, title, cols, dicts):
    editable = [c for c in cols if c["name"] not in AUDIT]
    # 列表列：优先编码/名称/状态，最多 8 列，末尾补创建时间
    priority = [c for c in editable if c["name"] in ("status",) or c["name"].endswith("_code")
                or c["name"].endswith("_name")]
    rest = [c for c in editable if c not in priority]
    column_cols = (priority + rest)[:8]
    if not any(c["name"] == "create_time" for c in column_cols):
        pass

    lines = ["import { BasicColumn, FormSchema } from '/@/components/Table';", "",
             "/** 列表列 */", "export const columns: BasicColumn[] = ["]
    for c in column_cols:
        field = camel(c["name"])
        data_index = field + "_dictText" if field in dicts else field
        width = ", width: 100" if field in dicts or field.endswith("Status") else ""
        lines.append("  { title: '%s', align: 'center', dataIndex: '%s'%s }," % (label_of(c), data_index, width))
    lines.append("  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },")
    lines.append("];")
    lines.append("")

    # 查询条件：前两个文本字段 + 状态
    search_cols = [c for c in editable if not is_number(c) and not is_date(c)][:2]
    lines += ["/** 查询条件 */", "export const searchFormSchema: FormSchema[] = ["]
    for c in search_cols:
        field = camel(c["name"])
        if field in dicts:
            lines.append("  { label: '%s', field: '%s', component: 'JDictSelectTag', componentProps: { dictCode: '%s' }, colProps: { span: 6 } },"
                         % (label_of(c), field, dicts[field]))
        else:
            lines.append("  { label: '%s', field: '%s', component: 'Input', colProps: { span: 6 } }," % (label_of(c), field))
    lines.append("];")
    lines.append("")

    # 表单：可编辑字段（最多 12 个），字典/日期/数字分别用对应组件
    form_cols = [c for c in editable if not is_date(c) or c["name"] not in ("create_time",)][:12]
    lines += ["/** 新增/编辑表单 */", "export const formSchema: FormSchema[] = ["]
    for c in form_cols:
        field = camel(c["name"])
        if field in dicts:
            comp = "component: 'JDictSelectTag',\n    componentProps: { dictCode: '%s' }," % dicts[field]
        elif is_date(c):
            comp = "component: 'DatePicker',\n    componentProps: { showTime: true, valueFormat: 'YYYY-MM-DD HH:mm:ss' },"
        elif is_number(c):
            comp = "component: 'InputNumber',"
        else:
            comp = "component: 'Input',"
        required = "required: true," if not c["nullable"] and c["name"] not in ("remarks", "remark", "description") else ""
        lines.append("  {\n    label: '%s',\n    field: '%s',\n    %s\n    %s\n    colProps: { span: 12 },\n  },"
                     % (label_of(c), field, comp, required))
    lines.append("];")
    lines.append("")
    return "\n".join(lines)


def build_vue(entity, title, folder):
    return '''<template>
  <div>
    <BasicTable @register="registerTable" :rowSelection="rowSelection">
      <template #tableTitle>
        <a-button type="primary" preIcon="ant-design:plus-outlined" @click="handleAdd">新增</a-button>
        <a-button type="primary" preIcon="ant-design:export-outlined" @click="onExportXls">导出</a-button>
        <a-dropdown v-if="selectedRowKeys.length > 0">
          <template #overlay>
            <a-menu>
              <a-menu-item key="1" @click="batchHandleDelete">
                <Icon icon="ant-design:delete-outlined" />
                删除
              </a-menu-item>
            </a-menu>
          </template>
          <a-button>批量操作
            <Icon icon="mdi:chevron-down" />
          </a-button>
        </a-dropdown>
      </template>
      <template #action="{ record }">
        <TableAction :actions="getTableAction(record)" />
      </template>
    </BasicTable>

    <BasicModal @register="registerModal" :title="modalTitle" @ok="handleSubmit" :width="680" :destroyOnClose="true">
      <BasicForm @register="registerForm" />
    </BasicModal>
  </div>
</template>

<script lang="ts" name="goods-%(entity_lower)s" setup>
  import { ref, computed, unref } from 'vue';
  import { BasicTable, TableAction } from '/@/components/Table';
  import { BasicModal, useModal } from '/@/components/Modal';
  import { BasicForm, useForm } from '/@/components/Form';
  import { useListPage } from '/@/hooks/system/useListPage';
  import { columns, searchFormSchema, formSchema } from './%(entity)s.data';
  import { list, deleteOne, batchDelete, saveOrUpdate, getExportUrl } from './%(entity)s.api';

  const { tableContext, onExportXls } = useListPage({
    tableProps: {
      title: '%(title)s',
      api: list,
      columns,
      canResize: false,
      formConfig: {
        schemas: searchFormSchema,
        autoSubmitOnEnter: true,
      },
      actionColumn: {
        width: 120,
        fixed: 'right',
      },
    },
    exportConfig: {
      name: '%(title)s',
      url: getExportUrl,
    },
  });

  const [registerTable, { reload }, { rowSelection, selectedRowKeys }] = tableContext;

  const isUpdate = ref(true);
  const modalTitle = computed(() => (unref(isUpdate) ? '编辑%(title)s' : '新增%(title)s'));

  const [registerForm, { resetFields, setFieldsValue, validate }] = useForm({
    labelWidth: 110,
    schemas: formSchema,
    showActionButtonGroup: false,
    baseColProps: { span: 12 },
  });

  const [registerModal, { openModal }] = useModal();

  function handleAdd() {
    isUpdate.value = false;
    openModal(true, { isUpdate: false });
    resetFields();
  }

  function handleEdit(record: Recordable) {
    isUpdate.value = true;
    openModal(true, { record, isUpdate: true });
    setFieldsValue(record);
  }

  async function handleSubmit() {
    const values = await validate();
    await saveOrUpdate(values, unref(isUpdate));
    closeModalAndReload();
  }

  async function handleDelete(record: Recordable) {
    await deleteOne({ id: record.id }, handleSuccess);
  }

  async function batchHandleDelete() {
    await batchDelete({ ids: selectedRowKeys.value }, handleSuccess);
  }

  function closeModalAndReload() {
    handleSuccess();
  }

  function handleSuccess() {
    selectedRowKeys.value = [];
    reload();
  }

  function getTableAction(record: Recordable) {
    return [
      {
        label: '编辑',
        onClick: handleEdit.bind(null, record),
      },
      {
        label: '删除',
        color: 'error',
        popConfirm: {
          title: '是否确认删除',
          confirm: handleDelete.bind(null, record),
          placement: 'topLeft',
        },
      },
    ];
  }
</script>

<style lang="less" scoped>
  :deep(.ant-picker),
  :deep(.ant-input-number) {
    width: 100%%;
  }
</style>
''' % {"entity": entity, "entity_lower": entity[0].lower() + entity[1:],
       "title": title, "folder": folder}


def main():
    cfg = json.load(open(os.path.join(BASE, "config.json"), encoding="utf-8"))
    tables = parse_ddl(SQL_PATH)
    os.makedirs(VIEWS, exist_ok=True)
    count = 0
    for table, title in PAGES.items():
        if table not in tables or table not in cfg:
            print("skip", table)
            continue
        entity = cfg[table]["entity"]
        path = cfg[table]["path"]
        dicts = {camel(k): v for k, v in cfg[table].get("dicts", {}).items()}
        files = {
            entity + ".api.ts": build_api(entity, path, title),
            entity + ".data.ts": build_data(entity, title, tables[table], dicts),
            entity + "List.vue": build_vue(entity, title, "goods"),
        }
        for name, content in files.items():
            with open(os.path.join(VIEWS, name), "w", encoding="utf-8", newline="\n") as f:
                f.write(content)
            count += 1
    print("生成 %d 个前端文件 -> %s" % (count, VIEWS))


if __name__ == "__main__":
    main()

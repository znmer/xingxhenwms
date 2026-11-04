import { BasicColumn, FormSchema } from '/@/components/Table';
import { list as warehouseList } from './WmsWarehouses.api';

/** 列表列 */
export const columns: BasicColumn[] = [
  { title: '仓库代码', align: 'center', dataIndex: 'warehouseCode' },
  { title: '仓库名称', align: 'center', dataIndex: 'warehouseName' },
  { title: '仓库属性', align: 'center', dataIndex: 'warehouseAttr_dictText' },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

/** 查询条件 */
export const searchFormSchema: FormSchema[] = [
  { label: '仓库代码', field: 'warehouseCode', component: 'Input', colProps: { span: 6 } },
  { label: '仓库名称', field: 'warehouseName', component: 'Input', colProps: { span: 6 } },
  {
    label: '状态',
    field: 'status',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'wms_status' },
    colProps: { span: 6 },
  },
];

/** 新增/编辑表单 */
export const formSchema: FormSchema[] = [
  {
    label: '仓库代码',
    field: 'warehouseCode',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '仓库名称',
    field: 'warehouseName',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '仓库属性',
    field: 'warehouseAttr',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'warehouse_attr' },
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '状态',
    field: 'status',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'wms_status' },
    defaultValue: 'ACTIVE',
    required: true,
    colProps: { span: 12 },
  },
];

/** 供其他页面下拉复用的仓库 api */
export const warehouseOptionsApi = warehouseList;

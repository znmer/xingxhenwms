import { BasicColumn, FormSchema } from '/@/components/Table';
import { list as warehouseList } from './WmsWarehouses.api';

export const columns: BasicColumn[] = [
  { title: '库区编码', align: 'center', dataIndex: 'zoneCode' },
  { title: '库区名称', align: 'center', dataIndex: 'zoneName' },
  { title: '库区类型', align: 'center', dataIndex: 'zoneType_dictText' },
  { title: '所属仓库', align: 'center', dataIndex: 'warehouseName' },
  { title: '是否可售', align: 'center', dataIndex: 'isSellable_dictText', width: 100 },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
  { title: '创建时间', align: 'center', dataIndex: 'createTime', width: 160 },
];

export const searchFormSchema: FormSchema[] = [
  { label: '库区编码', field: 'zoneCode', component: 'Input', colProps: { span: 6 } },
  { label: '库区名称', field: 'zoneName', component: 'Input', colProps: { span: 6 } },
  {
    label: '所属仓库',
    field: 'warehouseId',
    component: 'ApiSelect',
    componentProps: {
      api: warehouseList,
      params: { pageSize: 1000 },
      resultField: 'records',
      labelField: 'warehouseName',
      valueField: 'id',
    },
    colProps: { span: 6 },
  },
];

export const formSchema: FormSchema[] = [
  {
    label: '库区编码',
    field: 'zoneCode',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '库区名称',
    field: 'zoneName',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '库区类型',
    field: 'zoneType',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'location_type' },
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '所属仓库',
    field: 'warehouseId',
    component: 'ApiSelect',
    componentProps: {
      api: warehouseList,
      params: { pageSize: 1000 },
      resultField: 'records',
      labelField: 'warehouseName',
      valueField: 'id',
    },
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '是否可售',
    field: 'isSellable',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'is_sellable' },
    defaultValue: '1',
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

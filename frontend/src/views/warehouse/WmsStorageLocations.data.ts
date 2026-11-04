import { BasicColumn, FormSchema } from '/@/components/Table';
import { list as warehouseList } from './WmsWarehouses.api';
import { listByWarehouseId } from './WmsStorageZones.api';

export const columns: BasicColumn[] = [
  { title: '储位编码', align: 'center', dataIndex: 'locationCode' },
  { title: '储位类别', align: 'center', dataIndex: 'locationCategory' },
  { title: '库位类型', align: 'center', dataIndex: 'locationType_dictText' },
  { title: '所属库区', align: 'center', dataIndex: 'zoneName' },
  { title: '所属仓库', align: 'center', dataIndex: 'warehouseName' },
  { title: '巷道', align: 'center', dataIndex: 'locationAisle', width: 80 },
  { title: '排', align: 'center', dataIndex: 'locationLine', width: 70 },
  { title: '层', align: 'center', dataIndex: 'locationLayer', width: 70 },
  { title: '状态', align: 'center', dataIndex: 'status_dictText', width: 100 },
];

export const searchFormSchema: FormSchema[] = [
  { label: '储位编码', field: 'locationCode', component: 'Input', colProps: { span: 6 } },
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
  {
    label: '库位类型',
    field: 'locationType',
    component: 'JDictSelectTag',
    componentProps: { dictCode: 'location_type' },
    colProps: { span: 6 },
  },
];

export const formSchema: FormSchema[] = [
  {
    label: '储位编码',
    field: 'locationCode',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '储位类别',
    field: 'locationCategory',
    component: 'Input',
    required: true,
    colProps: { span: 12 },
  },
  {
    label: '库位类型',
    field: 'locationType',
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
    label: '所属库区',
    field: 'zoneId',
    component: 'ApiSelect',
    componentProps: ({ formModel }) => ({
      api: listByWarehouseId,
      params: { warehouseId: formModel.warehouseId },
      labelField: 'zoneName',
      valueField: 'id',
    }),
    required: true,
    colProps: { span: 12 },
  },
  { label: '巷道', field: 'locationAisle', component: 'Input', colProps: { span: 6 } },
  { label: '排', field: 'locationLine', component: 'Input', colProps: { span: 6 } },
  { label: '列', field: 'locationRank', component: 'Input', colProps: { span: 6 } },
  { label: '层', field: 'locationLayer', component: 'Input', colProps: { span: 6 } },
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
